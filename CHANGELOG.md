# Changelog

Formato: versão, data e o que mudou. Os APKs ficam em `releases/para-voce-vX.Y.Z.apk` (fora do git,
porque embutem a chave da API) e cada versão tem uma tag `vX.Y.Z` no git.

## [1.0.1] — 2026-10-24

### Melhorado
- Troca de aba sem engasgo: cada aba fica montada depois da primeira visita (escondida e sem foco quando não está
  selecionada) e o Explorar é pré-montado alguns segundos após a abertura. Pior frame na troca de aba caiu de ~300 ms
  para ~45–65 ms na TV.

## [1.0.0] — 2026-10-24

Primeira versão estável (MVP), instalada e testada na TV TCL (Android 9).

### Adicionado
- Launcher "Para você" para Android TV em Kotlin + Compose for TV (atividade HOME/LEANBACK_LAUNCHER, `singleTask`, banner próprio).
- Aba **SPFC**: próximo jogo do São Paulo em destaque e os dois seguintes; "AO VIVO" com placar quando há jogo acontecendo.
  Dados da football-data.org (Brasileirão), cache em disco de 6 h (1 min com jogo ao vivo), funciona offline com o último cache.
- Canais de transmissão editáveis em `app/src/main/assets/transmissoes.json` (preparado para URL remota).
- **Dock** de favoritos com banners oficiais; editor (lápis) para adicionar, remover e reordenar, salvo em DataStore.
- Aba **Explorar**: todos os apps de TV instalados, em ordem alfabética.
- Atalhos de sistema: **Entradas/HDMI** (seletor de fontes da TCL), rede/Wi-Fi e Configurações. Relógio e logo no topo.
- Scripts `.sh` e `.ps1`: `backup-estado`, `checar-tv`, `ativar-launcher`, `restaurar-original`, `instalar-versao`, `medir-abertura` (só `.sh`).

### Desempenho
- Abertura a frio ~1,5 s (mediana) na TV; app parado não desenha frames nem usa CPU. Detalhes em `docs/PERFORMANCE.md`.
