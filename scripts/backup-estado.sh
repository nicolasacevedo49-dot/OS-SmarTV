#!/usr/bin/env bash
# Tira um retrato (somente leitura) do estado da TV.
# - Primeira execução: cria backups/original/ (feito UMA vez, nunca sobrescrito).
# - Execuções seguintes: cria backups/snapshots/AAAA-MM-DD-HHMM/.
# Nenhum comando aqui altera a TV: só listagens, leituras e "adb pull".
set -euo pipefail
source "$(dirname "$0")/lib/comum.sh"

conecta_tv

if [ -d "$BACKUP_ORIGINAL" ]; then
  DEST="$RAIZ/backups/snapshots/$(date +%Y-%m-%d-%H%M)"
  TIPO="Snapshot"
  if [ -d "$DEST" ]; then echo "Já existe um snapshot neste minuto: $DEST"; exit 1; fi
  echo "backups/original/ já existe — não será refeito. Criando snapshot em $DEST"
else
  DEST="$BACKUP_ORIGINAL"
  TIPO="Backup ORIGINAL"
  echo "Criando backup original em $DEST"
fi
mkdir -p "$DEST"

DESCRICOES=()
captura() { # captura <arquivo> <descrição> <comando no shell da TV...>
  local arq="$1" desc="$2"; shift 2
  tvsh "$@" > "$DEST/$arq" 2>&1 || echo "(comando retornou erro)" >> "$DEST/$arq"
  DESCRICOES+=("$arq|$desc|\`$*\`")
  echo "  ok  $arq"
}
captura_ordenado() {
  local arq="$1" desc="$2"; shift 2
  tvsh "$@" 2>&1 | sort > "$DEST/$arq" || true
  DESCRICOES+=("$arq|$desc (ordenado)|\`$*\`")
  echo "  ok  $arq"
}

captura_ordenado packages-all.txt       "Todos os pacotes, com caminho do APK"         pm list packages -f
captura_ordenado packages-disabled.txt  "Pacotes desativados"                          pm list packages -d
captura_ordenado packages-enabled.txt   "Pacotes ativos"                               pm list packages -e
captura_ordenado packages-3rdparty.txt  "Pacotes de terceiros"                         pm list packages -3
captura_ordenado packages-system.txt    "Pacotes de sistema"                           pm list packages -s
captura_ordenado packages-with-uninstalled.txt "Pacotes incluindo os removidos para o usuário 0" pm list packages -u
captura home-resolve-activity.txt   "Launcher padrão (quem responde ao HOME); última linha = componente" cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
captura home-candidates.txt         "Todas as atividades candidatas a HOME"        cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME
# Obs.: no Android 9 "dumpsys package preferred-activities" não é um argumento válido (gera o dump
# completo, ~30 MB); os argumentos corretos são "preferred" e "preferred-xml".
captura preferred.txt               "Atividades preferidas (vazio = nenhuma)"      dumpsys package preferred
captura preferred-xml.txt           "Atividades preferidas em XML"                 dumpsys package preferred-xml
captura settings-global.txt         "Configurações globais"                        settings list global
captura settings-secure.txt         "Configurações seguras"                        settings list secure
captura settings-system.txt         "Configurações de sistema"                     settings list system
captura getprop.txt                 "Todas as propriedades do sistema"             getprop
captura users.txt                   "Usuários do Android"                          pm list users
captura wm-size.txt                 "Resolução da tela"                            wm size
captura wm-density.txt              "Densidade da tela"                            wm density
captura meminfo.txt                 "Memória (/proc/meminfo)"                      cat /proc/meminfo

LAUNCHER="$(tail -n 1 "$DEST/home-resolve-activity.txt" | cut -d/ -f1)"
captura launcher-dumpsys.txt "dumpsys do pacote do launcher original ($LAUNCHER)" dumpsys package "$LAUNCHER"

# Cópia do APK do launcher original (versão instalada + cópia de fábrica em /system, se legível).
mkdir -p "$DEST/launcher-apk"
NOTA_APK=""
for caminho in $(tvsh pm path "$LAUNCHER" | sed -n 's/^package://p'); do
  if adbtv pull "$caminho" "$(caminho_local "$DEST/launcher-apk/$(basename "$caminho")")" >/dev/null 2>&1; then
    echo "  ok  launcher-apk/$(basename "$caminho")"
  else
    NOTA_APK+="- Falha ao copiar $caminho (permissão?)\n"
  fi
done
CODIGO_SISTEMA="$(grep -o 'codePath=/system[^ ]*' "$DEST/launcher-dumpsys.txt" | head -n 1 | cut -d= -f2 || true)"
if [ -n "$CODIGO_SISTEMA" ]; then
  mkdir -p "$DEST/launcher-apk/fabrica"
  if adbtv pull "$CODIGO_SISTEMA" "$(caminho_local "$DEST/launcher-apk/fabrica")" >/dev/null 2>&1; then
    echo "  ok  launcher-apk/fabrica (cópia de $CODIGO_SISTEMA)"
  else
    NOTA_APK+="- Falha ao copiar a versão de fábrica em $CODIGO_SISTEMA (permissão?)\n"
  fi
fi

# MANIFEST.md com descrição e sha256 de cada arquivo.
{
  echo "# $TIPO do estado da TV"
  echo
  echo "Data: $(date '+%Y-%m-%d %H:%M:%S %z')"
  echo "TV: $TV — modelo $(grep -F '[ro.product.model]' "$DEST/getprop.txt" | sed 's/.*: \[\(.*\)\]/\1/'), Android $(grep -F '[ro.build.version.release]' "$DEST/getprop.txt" | sed 's/.*: \[\(.*\)\]/\1/')"
  echo "Launcher padrão no momento do backup: \`$(tail -n 1 "$DEST/home-resolve-activity.txt")\`"
  echo
  echo "Estes arquivos são somente leitura e NUNCA devem ser editados ou sobrescritos."
  echo "São a referência usada por \`scripts/restaurar-original\` para desfazer alterações."
  echo
  echo "## Arquivos"
  echo
  echo "| Arquivo | Descrição | Comando na TV |"
  echo "|---|---|---|"
  for d in "${DESCRICOES[@]}"; do
    IFS='|' read -r a desc cmd <<< "$d"
    echo "| \`$a\` | $desc | $cmd |"
  done
  echo "| \`launcher-apk/\` | APK(s) do launcher original ($LAUNCHER): instalado + cópia de fábrica | \`pm path\` + \`adb pull\` |"
  echo
  if [ -n "$NOTA_APK" ]; then echo "## Observações"; echo; printf "%b" "$NOTA_APK"; echo; fi
  echo "## Checksums (sha256)"
  echo
  echo '```'
  (cd "$DEST" && find . -type f ! -name MANIFEST.md | sort | sed 's|^\./||' | while read -r f; do sha256sum "$f"; done)
  echo '```'
} > "$DEST/MANIFEST.md"
echo "  ok  MANIFEST.md"

# Somente leitura (Windows: atributo R; Linux/macOS: sem permissão de escrita).
chmod -R a-w "$DEST" 2>/dev/null || true
if command -v attrib >/dev/null 2>&1 || command -v attrib.exe >/dev/null 2>&1; then
  (cd "$DEST" && attrib +R "*" /S >/dev/null 2>&1) || true
fi
echo "Pronto: $DEST"
