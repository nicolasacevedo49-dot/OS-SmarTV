# Funções compartilhadas pelos scripts .sh (carregado com "source").
# Nada aqui altera o estado da TV: só localiza o adb e faz leituras.

# Impede o Git Bash (Windows) de converter caminhos como /proc/meminfo
# em caminhos do Windows ao passá-los para o adb.
export MSYS_NO_PATHCONV=1
export MSYS2_ARG_CONV_EXCL="*"

RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
TV_IP="${TV_IP:-192.168.15.6}"
TV="${TV:-$TV_IP:5555}"
PACOTE_APP="br.com.paravoce.launcher"
ATIVIDADE_APP="$PACOTE_APP/.MainActivity"
BACKUP_ORIGINAL="$RAIZ/backups/original"

acha_adb() {
  if command -v adb >/dev/null 2>&1; then command -v adb; return; fi
  local candidatos=(
    "${ANDROID_HOME:-}/platform-tools/adb"
    "${ANDROID_HOME:-}/platform-tools/adb.exe"
    "${ANDROID_SDK_ROOT:-}/platform-tools/adb"
    "${ANDROID_SDK_ROOT:-}/platform-tools/adb.exe"
    "${LOCALAPPDATA:-}/Android/Sdk/platform-tools/adb.exe"
    "$HOME/AppData/Local/Android/Sdk/platform-tools/adb.exe"
    "$HOME/Library/Android/sdk/platform-tools/adb"
    "$HOME/Android/Sdk/platform-tools/adb"
  )
  for c in "${candidatos[@]}"; do
    if [ -n "$c" ] && [ -x "$c" ]; then echo "$c"; return; fi
  done
  return 1
}

ADB="$(acha_adb)" || { echo "ERRO: adb não encontrado. Instale o Android platform-tools ou defina ANDROID_HOME." >&2; exit 1; }

# Caminho local no formato que o adb entende (no Windows, C:\...; nos demais, inalterado).
caminho_local() {
  if command -v cygpath >/dev/null 2>&1; then cygpath -w "$1"; else echo "$1"; fi
}

# adb apontando sempre para a TV (nunca para outro aparelho conectado).
adbtv() { "$ADB" -s "$TV" "$@"; }

# Executa um comando no shell da TV removendo \r do fim das linhas.
tvsh() { "$ADB" -s "$TV" shell "$@" | tr -d '\r'; }

conecta_tv() {
  "$ADB" connect "$TV" >/dev/null 2>&1 || true
  local estado
  estado="$("$ADB" -s "$TV" get-state 2>&1 | tr -d '\r')"
  if [ "$estado" != "device" ]; then
    echo "ERRO: TV $TV não está acessível pelo ADB (estado: $estado)." >&2
    echo "      Verifique se a TV está ligada, na mesma rede, e aceite o pedido de autorização na tela." >&2
    return 1
  fi
}

# Espera a conexão voltar (o ADB por Wi-Fi às vezes cai alguns segundos, ex.: logo após instalar).
espera_tv() {
  local i
  for i in $(seq 1 15); do
    conecta_tv >/dev/null 2>&1 && return 0
    sleep 2
  done
  conecta_tv
}

# Componente (pacote/atividade) que responde ao botão HOME agora.
launcher_ativo() {
  tvsh cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -n 1
}

# Lista de pacotes (só os nomes, ordenados) para uma flag do "pm list packages".
lista_pacotes() {
  tvsh pm list packages "$@" | sed -n 's/^package://p' | sed 's/.*=//' | sort -u
}

# Pacote do launcher original, lido do backup.
launcher_original_componente() {
  tail -n 1 "$BACKUP_ORIGINAL/home-resolve-activity.txt" | tr -d '\r'
}
launcher_original_pacote() {
  launcher_original_componente | cut -d/ -f1
}

app_instalado() {
  tvsh pm list packages "$PACOTE_APP" | grep -qx "package:$PACOTE_APP"
}

# Pacotes que estavam ATIVOS no backup (todos menos os desativados).
pacotes_ativos_no_backup() {
  comm -23 \
    <(sed 's/.*=//; s/^package://' "$BACKUP_ORIGINAL/packages-all.txt" | tr -d '\r' | sort -u) \
    <(sed 's/^package://' "$BACKUP_ORIGINAL/packages-disabled.txt" | tr -d '\r' | sort -u)
}

# Compara o estado atual da TV com o backup e imprime um relatório.
# Retorna 0 se está idêntico no que importa, 1 caso contrário.
compara_com_backup() {
  local ok=0
  if [ ! -d "$BACKUP_ORIGINAL" ]; then
    echo "Sem backup em $BACKUP_ORIGINAL — nada para comparar."; return 1
  fi
  echo "== Comparação com o backup original ($(head -n 3 "$BACKUP_ORIGINAL/MANIFEST.md" | sed -n 's/^Data: //p'))"

  local orig atual
  orig="$(launcher_original_componente)"
  atual="$(launcher_ativo)"
  if [ "$orig" = "$atual" ]; then
    echo "[OK]  Launcher ativo: $atual (igual ao original)"
  else
    echo "[DIF] Launcher ativo: $atual (original: $orig)"; ok=1
  fi

  local desativados_agora
  desativados_agora="$(lista_pacotes -d)"
  local reativar
  reativar="$(comm -12 <(pacotes_ativos_no_backup) <(echo "$desativados_agora" | sed '/^$/d'))"
  if [ -z "$reativar" ]; then
    echo "[OK]  Nenhum pacote que estava ativo no backup está desativado agora"
  else
    echo "[DIF] Pacotes ativos no backup e DESATIVADOS agora:"; echo "$reativar" | sed 's/^/        - /'; ok=1
  fi

  local sumidos
  sumidos="$(comm -23 \
    <(sed 's/.*=//; s/^package://' "$BACKUP_ORIGINAL/packages-all.txt" | tr -d '\r' | sort -u) \
    <(lista_pacotes))"
  if [ -z "$sumidos" ]; then
    echo "[OK]  Todos os pacotes do backup continuam instalados"
  else
    echo "[DIF] Pacotes do backup que não estão instalados agora:"; echo "$sumidos" | sed 's/^/        - /'; ok=1
  fi

  local novos
  novos="$(comm -13 \
    <(sed 's/.*=//; s/^package://' "$BACKUP_ORIGINAL/packages-all.txt" | tr -d '\r' | sort -u) \
    <(lista_pacotes))"
  if [ -z "$novos" ]; then
    echo "[OK]  Nenhum pacote novo desde o backup"
  else
    echo "[INFO] Pacotes instalados depois do backup (não afetam o sistema):"; echo "$novos" | sed 's/^/        - /'
  fi

  if [ "$ok" -eq 0 ]; then
    echo "RESULTADO: estado IDÊNTICO ao backup no que importa (launcher e pacotes do sistema)."
  else
    echo "RESULTADO: há DIFERENÇAS em relação ao backup (veja as linhas [DIF])."
  fi
  return $ok
}
