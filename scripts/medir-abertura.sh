#!/usr/bin/env bash
# Mede a abertura a frio do app na TV N vezes e a memória (dumpsys meminfo).
# Usa "am start -S" (para o app e abre na sequência): a TCL reinicia em segundo plano o
# processo do último app usado, então um force-stop seguido de espera não mede abertura a frio.
# Só mexe no NOSSO app. Uso: scripts/medir-abertura.sh [N]
set -euo pipefail
source "$(dirname "$0")/lib/comum.sh"
N="${1:-5}"
conecta_tv
app_instalado || { echo "O app ($PACOTE_APP) não está instalado."; exit 1; }

echo "Compilação: $(tvsh dumpsys package dexopt | grep -A2 "\[$PACOTE_APP\]" | grep -o 'status=[^]]*' | head -1)"
totais=(); frames=()
for i in $(seq 1 "$N"); do
  tvsh logcat -c
  t="$(tvsh am start -S -W -n "$ATIVIDADE_APP" | sed -n 's/^TotalTime: //p')"
  sleep 4
  f="$(tvsh logcat -d -s ParaVoce/Inicio:I | sed -n 's/.*primeiro frame desenhado: +\([0-9]*\) ms.*/\1/p' | head -1)"
  totais+=("$t"); frames+=("${f:-0}")
  echo "  abertura $i: TotalTime ${t} ms | primeiro frame ${f:-?} ms após o início do processo"
  sleep 2
done
mediana() { local o=($(printf '%s\n' "$@" | sort -n)); echo "${o[$(($# / 2))]}"; }
echo "Mediana TotalTime: $(mediana "${totais[@]}") ms | mediana primeiro frame: $(mediana "${frames[@]}") ms"

sleep 3
echo "Memória (app aberto, depois de carregar):"
tvsh dumpsys meminfo "$PACOTE_APP" | grep -E "TOTAL( PSS)?:|Java Heap:|Native Heap:|Graphics:|Code:|TOTAL SWAP" | sed 's/^ */  /'
