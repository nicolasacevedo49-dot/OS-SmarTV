#!/usr/bin/env bash
# Instala na TV uma versão do app salva em releases/ (para atualizar ou voltar versão).
# Uso: scripts/instalar-versao.sh 1.0.0      (ou v1.0.0)
#      scripts/instalar-versao.sh            (lista as versões disponíveis)
set -euo pipefail
source "$(dirname "$0")/lib/comum.sh"

lista() {
  echo "Versões em releases/:"
  ls -1 "$RAIZ/releases/" 2>/dev/null | sed -n 's/^para-voce-v\(.*\)\.apk$/  \1/p'
}
V="${1:-}"
if [ -z "$V" ]; then lista; exit 1; fi
V="${V#v}"
APK="$RAIZ/releases/para-voce-v$V.apk"
if [ ! -f "$APK" ]; then echo "Não achei $APK"; lista; exit 1; fi

conecta_tv
echo "Instalando $(basename "$APK")..."
SAIDA="$(adbtv install -r -d "$(caminho_local "$APK")" 2>&1 || true)"
if ! echo "$SAIDA" | grep -q "^Success"; then
  if echo "$SAIDA" | grep -q "VERSION_DOWNGRADE"; then
    # Em TV de fábrica (build "user") o Android não deixa instalar versão mais antiga por cima.
    if [ "$(launcher_ativo | cut -d/ -f1)" = "$PACOTE_APP" ]; then
      echo "Para voltar a uma versão ANTERIOR é preciso desinstalar o app atual, mas ele é o launcher ativo agora."
      echo "Faça nesta ordem: scripts/restaurar-original.sh  ->  scripts/instalar-versao.sh $V  ->  scripts/ativar-launcher.sh"
      exit 1
    fi
    echo "Versão mais antiga que a instalada: é preciso desinstalar antes (os favoritos do dock voltam ao padrão)."
    read -r -p "Digite SIM para desinstalar e instalar a $V: " R
    [ "$R" = "SIM" ] || { echo "Cancelado."; exit 1; }
    adbtv uninstall "$PACOTE_APP" >/dev/null
    SAIDA="$(adbtv install "$(caminho_local "$APK")" 2>&1 || true)"
  fi
fi
echo "$SAIDA" | grep -q "^Success" || { echo "ERRO na instalação:"; echo "$SAIDA"; exit 1; }
echo "[OK]  Instalado."
espera_tv

# Abre uma vez (o app grava o perfil de otimização) e compila o NOSSO app para abrir mais rápido.
tvsh am start -W -n "$ATIVIDADE_APP" >/dev/null
sleep 10
tvsh cmd package compile -m speed-profile -f "$PACOTE_APP" >/dev/null && echo "[OK]  App otimizado (compilação AOT)."
echo "Versão na TV: $(tvsh dumpsys package "$PACOTE_APP" | sed -n 's/^ *versionName=//p' | head -1)"
