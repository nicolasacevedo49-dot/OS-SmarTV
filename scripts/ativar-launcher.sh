#!/usr/bin/env bash
# Torna o "Para você" o launcher da TV DESATIVANDO (não removendo) o launcher original.
# Totalmente reversível com: scripts/restaurar-original.sh
#
# Só age se: (1) backups/original/ existe e está completo; (2) o app está instalado;
# (3) o app abre de verdade (sem travar) agora. Pede confirmação, a não ser com --sim.
# Uso: scripts/ativar-launcher.sh [--sim]
set -euo pipefail
source "$(dirname "$0")/lib/comum.sh"
CONFIRMADO=0
[ "${1:-}" = "--sim" ] && CONFIRMADO=1

echo "== 1/4 Backup do estado original"
for f in MANIFEST.md home-resolve-activity.txt packages-all.txt packages-disabled.txt; do
  if [ ! -f "$BACKUP_ORIGINAL/$f" ]; then
    echo "ERRO: falta backups/original/$f. Sem backup completo não é seguro continuar."
    echo "      Rode scripts/backup-estado.sh com a TV no estado original."
    exit 1
  fi
done
ORIGINAL="$(launcher_original_pacote)"
if [ -z "$ORIGINAL" ] || [ "$ORIGINAL" = "$PACOTE_APP" ] || [ "$ORIGINAL" = "android" ]; then
  echo "ERRO: launcher original no backup inválido ('$ORIGINAL')."; exit 1
fi
echo "[OK]  Backup presente. Launcher original: $ORIGINAL"

echo "== 2/4 Conexão e app instalado"
conecta_tv
app_instalado || { echo "ERRO: o app não está instalado. Rode: scripts/instalar-versao.sh <versão>"; exit 1; }
ATUAL="$(launcher_ativo)"
if [ "${ATUAL%%/*}" = "$PACOTE_APP" ]; then
  echo "O Para você já é o launcher. Nada a fazer."; exit 0
fi
echo "[OK]  App instalado. Launcher ativo agora: $ATUAL"

echo "== 3/4 Teste: o app abre?"
SAIDA="$(tvsh am start -W -n "$ATIVIDADE_APP")"
if ! echo "$SAIDA" | grep -q "Status: ok"; then
  echo "ERRO: o app não abriu:"; echo "$SAIDA"; exit 1
fi
sleep 6
PID="$(tvsh pidof "$PACOTE_APP" || true)"
TOPO="$(tvsh dumpsys activity activities | grep -m1 mResumedActivity || true)"
if [ -z "$PID" ] || ! echo "$TOPO" | grep -q "$PACOTE_APP"; then
  echo "ERRO: o app abriu mas não continuou na tela (travou ou fechou). Não vou ativar."; exit 1
fi
echo "[OK]  App abriu e continua rodando (pid $PID)"

echo "== 4/4 Ativar"
echo "Isto vai DESATIVAR (não apagar) o launcher original '$ORIGINAL'."
echo "Para desfazer a qualquer momento: scripts/restaurar-original.sh"
echo "Leia antes docs/EMERGENCIA.md (o que fazer se a TV ficar em tela preta)."
if [ "$CONFIRMADO" -ne 1 ]; then
  read -r -p "Digite SIM para continuar: " RESPOSTA
  [ "$RESPOSTA" = "SIM" ] || { echo "Cancelado. Nada foi alterado."; exit 1; }
fi
tvsh pm disable-user --user 0 "$ORIGINAL"
sleep 2
NOVO="$(launcher_ativo)"
echo "Launcher ativo agora: $NOVO"
if [ "${NOVO%%/*}" = "$PACOTE_APP" ]; then
  tvsh input keyevent KEYCODE_HOME
  echo "[OK]  Pronto! Aperte Home no controle para confirmar."
elif echo "$NOVO" | grep -q "ResolverActivity"; then
  echo "[ATENÇÃO] O Android vai perguntar qual tela inicial usar: escolha 'Para você' e depois 'Sempre'."
  tvsh input keyevent KEYCODE_HOME
else
  echo "[ATENÇÃO] O Home não foi para o Para você ($NOVO). Desfazendo por segurança..."
  tvsh pm default-state --user 0 "$ORIGINAL"
  echo "Launcher original reativado. Nada mais foi alterado."
  exit 1
fi
