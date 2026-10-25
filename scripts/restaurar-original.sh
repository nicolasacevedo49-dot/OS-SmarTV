#!/usr/bin/env bash
# Volta a TV ao estado do backup (backups/original/):
#   1. reativa todo pacote que estava ativo no backup e agora está desativado;
#   2. reinstala (para o usuário) apps de sistema do backup que sumiram, quando possível;
#   3. com --remover-app, desinstala o Para você;
#   4. garante que o launcher padrão é o original;
#   5. imprime um relatório comparando com o backup.
# Uso: scripts/restaurar-original.sh [--remover-app]
set -uo pipefail
source "$(dirname "$0")/lib/comum.sh"
REMOVER=0
for a in "$@"; do
  case "$a" in
    --remover-app) REMOVER=1 ;;
    *) echo "Opção desconhecida: $a (use --remover-app)"; exit 1 ;;
  esac
done

if [ ! -f "$BACKUP_ORIGINAL/home-resolve-activity.txt" ]; then
  echo "ERRO: backups/original/ não encontrado. Sem ele não sei qual é o estado original."
  echo "      Último recurso: reset de fábrica (ver docs/EMERGENCIA.md)."
  exit 1
fi
conecta_tv || exit 1
ORIGINAL="$(launcher_original_pacote)"
ORIGINAL_COMP="$(launcher_original_componente)"

echo "== 1/4 Pacotes desativados que estavam ativos no backup"
REATIVAR="$(comm -12 <(pacotes_ativos_no_backup) <(lista_pacotes -d))"
if [ -z "$REATIVAR" ]; then
  echo "  nenhum"
else
  for p in $REATIVAR; do
    tvsh pm default-state --user 0 "$p" >/dev/null
    # Alguns apps vêm desativados de fábrica: se continuar desativado, força "ativo".
    if lista_pacotes -d | grep -qx "$p"; then tvsh pm enable --user 0 "$p" >/dev/null; fi
    if lista_pacotes -d | grep -qx "$p"; then echo "  [FALHOU] $p"; else echo "  [REATIVADO] $p"; fi
  done
fi

echo "== 2/4 Apps do backup que não estão instalados"
SUMIDOS="$(comm -23 <(sed 's/.*=//; s/^package://' "$BACKUP_ORIGINAL/packages-all.txt" | tr -d '\r' | sort -u) <(lista_pacotes))"
if [ -z "$SUMIDOS" ]; then
  echo "  nenhum"
else
  for p in $SUMIDOS; do
    if tvsh cmd package install-existing "$p" 2>&1 | grep -qi "installed"; then
      echo "  [REINSTALADO] $p"
    else
      echo "  [NÃO DÁ PARA RESTAURAR AQUI] $p — reinstale pela Play Store"
    fi
  done
fi

echo "== 3/4 App Para você"
if [ "$REMOVER" -eq 1 ]; then
  if app_instalado; then
    adbtv uninstall "$PACOTE_APP" >/dev/null && echo "  [DESINSTALADO] $PACOTE_APP"
  else
    echo "  já não estava instalado"
  fi
else
  echo "  mantido (use --remover-app para desinstalar)"
fi

echo "== 4/4 Launcher padrão"
ATUAL="$(launcher_ativo)"
if [ "$ATUAL" = "$ORIGINAL_COMP" ]; then
  echo "  [OK] Home -> $ATUAL"
else
  # Ex.: alguém escolheu "Sempre" para o Para você num diálogo. Fixa o original como padrão.
  tvsh cmd package set-home-activity --user 0 "$ORIGINAL_COMP" >/dev/null 2>&1 || true
  ATUAL="$(launcher_ativo)"
  if [ "$ATUAL" = "$ORIGINAL_COMP" ]; then
    echo "  [OK] Home -> $ATUAL (definido como padrão)"
  else
    echo "  [ATENÇÃO] Home -> $ATUAL; esperado $ORIGINAL_COMP. Tente com --remover-app."
  fi
fi
tvsh input keyevent KEYCODE_HOME

echo
compara_com_backup
