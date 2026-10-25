#!/usr/bin/env bash
# Testa a conexão ADB com a TV e mostra qual launcher está ativo. SOMENTE LEITURA.
# Uso: scripts/checar-tv.sh            (IP padrão 192.168.15.6; outro: TV_IP=... scripts/checar-tv.sh)
set -uo pipefail
source "$(dirname "$0")/lib/comum.sh"

echo "== Conexão"
if ! conecta_tv; then
  echo "Dica: na TV, Configurações > Preferências do dispositivo > Sobre: confira o IP; e aceite o pedido de depuração."
  exit 1
fi
echo "[OK]  ADB conectado em $TV ($(tvsh getprop ro.product.model), Android $(tvsh getprop ro.build.version.release))"

echo "== Launcher"
ATIVO="$(launcher_ativo)"
echo "Ativo agora (botão Home): $ATIVO"
if [ "${ATIVO%%/*}" = "$PACOTE_APP" ]; then echo "  -> o Para você É o launcher"; else echo "  -> o Para você NÃO é o launcher (funciona como app comum)"; fi

if [ -f "$BACKUP_ORIGINAL/home-resolve-activity.txt" ]; then
  ORIGINAL="$(launcher_original_pacote)"
  if lista_pacotes -d | grep -qx "$ORIGINAL"; then estado="DESATIVADO"; else estado="ativo"; fi
  echo "Launcher original (do backup): $ORIGINAL — $estado"
fi

echo "== App Para você"
if app_instalado; then
  versao="$(tvsh dumpsys package "$PACOTE_APP" | sed -n 's/^ *versionName=//p' | head -1)"
  echo "Instalado: versão $versao"
else
  echo "Não instalado"
fi

if [ -d "$BACKUP_ORIGINAL" ]; then
  echo
  compara_com_backup || true
fi
