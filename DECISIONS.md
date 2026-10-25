# Decisões técnicas

Registro das escolhas feitas durante o desenvolvimento (24/10/2026), com o motivo de cada uma.
Quando algo não pôde ser verificado, isso está dito explicitamente.

## 1. Ambiente e versões

- **JDK 21** (já instalado) em vez do 17: o AGP 8.13 exige JDK 17 ou mais novo; o bytecode do app é gerado para Java 17 (`jvmTarget = 17`).
- **Gradle 8.14, AGP 8.13.0, Kotlin 2.2.20**: já estavam no cache local do Gradle (build mais rápido e sem downloads).
- **Bibliotecas fixadas em versões estáveis do fim de 2025** (Compose BOM 2025.10.00, tv-material 1.0.1, Coil 3.3.0, Retrofit 3.0.0, OkHttp 4.12.0, kotlinx.serialization 1.9.0, DataStore 1.1.7). Existem versões mais novas, mas várias exigem compileSdk 37/AGP 9; preferi um conjunto comprovadamente compatível. Atualizar é trocar números em `gradle/libs.versions.toml`.
- Pacote do app: `br.com.paravoce.launcher`.

## 2. Fonte dos jogos do São Paulo

**Verificado (24/10/2026):**
- football-data.org, plano gratuito: 10 req/min; a lista pública de competições (`/v4/competitions`) mostra que o plano gratuito (TIER_ONE) cobre **só o Brasileirão Série A**. Copa do Brasil, Libertadores e Sul-Americana estão no TIER_FOUR (planos pagos). A página de preços diz que no gratuito placares e calendários vêm "com atraso".
- A chave em `local.properties` é da **football-data.org** (32 caracteres hex). Ela funciona, mas na primeira hora respondeu de forma **intermitente** `HTTP 400 "Your API token is invalid"` para a mesma consulta (alternando com 200), o que parece propagação de chave recém-criada. O app tenta de novo até 3 vezes e, se ainda falhar, usa o cache.
- API-Football (api-sports.io): a mesma chave foi recusada (é de outro serviço). O site deles bloqueou a leitura automática da documentação (HTTP 403), então **não consegui confirmar** se o plano gratuito (100 req/dia) libera a temporada atual.

**Decisão:** football-data.org como fonte principal (a chave é dela e o Brasileirão está coberto). Implementei também `FonteApiFootball`, ativável com `FOOTBALL_API_PROVIDER=api-football` no `local.properties`, para o caso de você querer jogos de copa. Ela **não foi testada contra a API real** (sem chave válida); só a conversão de JSON tem teste unitário. Limitação conhecida: com a football-data gratuita, jogos de Copa do Brasil e Libertadores **não aparecem**.

- IDs do São Paulo: 1776 na football-data (confirmado pelo escudo e pela API); 126 na API-Football (não verificado).
- A API devolve a sigla "PAU" para o São Paulo e "Paranaense" para o Athletico; o app corrige para "SAO" e "Athletico-PR".
- Escudos: as URLs PNG que a API fornece, com cache em disco do Coil (funcionam offline depois da primeira vez).

## 3. Fuso horário fixo em −03:00

A TV está configurada como `GMT-03:00`, mas a base de fusos interna do Android 9 dela ainda aplica **horário de verão** em `America/Sao_Paulo` a partir de novembro (o Brasil aboliu o horário de verão em 2019). No primeiro teste, o jogo de 04/11 apareceu às 22:30 em vez de 21:30. O app usa deslocamento fixo de −03:00 (`FUSO_SP` em `Modelos.kt`). Se o horário de verão voltar a existir, é ali que se muda.

## 4. Cache e atualização dos jogos

- Cache em disco (`jogos-cache.json`) válido por **6 h**; com jogo ao vivo (ou no horário em que deveria estar), **1 min** na football-data e 3 min na API-Football (100 req/dia não aguentam 1/min por 2 h).
- A atualização roda **só com a tela visível** (`repeatOnLifecycle(STARTED)`): nenhum serviço, alarme ou WorkManager em segundo plano.
- Sem internet: mostra o último cache (mesmo vencido) e a linha de status diz "Offline · jogos de …". Sem cache e sem internet (ou sem chave): mostra os jogos **de exemplo** da imagem de referência, com aviso na tela.

## 5. Transmissões

- `app/src/main/assets/transmissoes.json`, editado à mão. Casa por **data no horário de Brasília + nome do adversário** (sem acento, basta conter o nome). Sem entrada: "Transmissão a confirmar".
- Os 3 itens iniciais foram **copiados da imagem de referência** — conferir antes de confiar.
- Preparado para URL remota: `TRANSMISSOES_URL=` no `local.properties` (cache de 6 h; sem rede usa o último download ou o arquivo do app).
- Clique no card do jogo abre o primeiro app de transmissão instalado (Premiere/Globo/Globoplay → Globoplay; Ge TV/CazéTV → YouTube etc.; tabela em `AppsDeTransmissao.kt`).

## 6. Design e interação

- **Cores**: meio-termo entre a especificação (#0E131C / #1A2130) e a imagem de referência (bem mais clara: fundo ~#1B1D29, card ~#393E51). Em painel de TV barato, tons muito escuros "somem" no preto; usei fundo #151C2A→#0E131C e cards com gradiente #283044→#1A2130.
- Layout em 960×540 dp com margens de overscan de 48 dp (laterais) e 27 dp (topo/base), medidas conferidas em captura da TV.
- **Abas mudam ao receber foco** (padrão de TV). Cima, a partir de qualquer card ou da 1ª linha do Explorar, vai para a aba selecionada (e não para os botões do topo).
- **Foco**: escala 1,05 + borda branca de 2 dp. Na aba selecionada (pílula branca) o foco ganha um anel branco por fora, porque borda branca sobre fundo branco não apareceria.
- **Superfície focável própria** em vez do `Surface` do tv-material (ver §8). Continuo usando o tv-material para tema, `Text` e `Icon`.
- **Ícones** desenhados a partir dos paths do Material (Apache 2.0) em `Icones.kt`, em vez da biblioteca `material-icons-extended` inteira.
- **Logo** (`logo.png`): o PNG já tinha fundo transparente (64% dos pixels com alpha 0) — nada foi removido. Reduzida para 76 px de altura (2× os 28 dp exibidos) em `drawable-nodpi/logo_topo.png`; não recebe foco. **Banner e ícone do app não usam a logo**: banner gerado só com "Para você".
- **Home** com o app aberto: volta para a aba SPFC com foco no destaque. **Voltar** na tela inicial não faz nada quando o app é o launcher (quando é um app comum, fecha).
- **Editor de favoritos**: a grade de baixo mostra *todos* os apps com um ✓ nos que já estão no dock; OK põe/tira. Assim o item nunca some e o foco não se perde (a primeira versão removia o item da grade e o foco se perdia).
- Dock padrão: Netflix, YouTube, Prime Video, Disney+, Max (`com.wbd.stream` ou o antigo `com.hbo.hbonow`), Apple TV, Globoplay, Spotify — só os instalados; os outros aparecem sozinhos quando instalados, até a primeira edição manual.

## 7. Atalhos de sistema

- **Entradas/HDMI**: o seletor de fontes da TCL é `com.tcl.sourcemananger/com.tcl.sourcemanager.MainActivity` (com "nn" no pacote) e responde à intent padrão `com.android.tv.action.VIEW_INPUTS`. O launcher Google também responde a ela; por isso o app chama a da TCL **explicitamente** (sem "Abrir com"). Testado na TV: abre o painel "Escolha da Fonte" (TV, HDMI 1, HDMI 2, AV…).
- **Rede** (`Settings.ACTION_WIFI_SETTINGS`) e **Configurações** (`Settings.ACTION_SETTINGS`) com `FLAG_ACTIVITY_CLEAR_TASK`: sem isso o Android reabria a última tela usada dentro de Configurações (na TV abriu "Status").

## 8. Desempenho

Medições completas em `docs/PERFORMANCE.md`. O que foi feito, em ordem de impacto:

1. **Cache em disco da lista de apps e dos banners**: ler o nome ou o banner de um app obriga o Android a abrir o APK dele (20–70 ms cada nesta CPU); o trace mostrou ~500 ms de CPU nisso a cada abertura.
2. **Carregamentos adiados para depois do primeiro frame** (apps, favoritos, jogos).
3. **Sem o `Surface` do tv-material**: cada um cria vários estados animados; trocado por modificadores simples (só a escala anima, 120 ms).
4. **EmojiCompat desligado** (vinha junto do Compose e carregava uma fonte na abertura).
5. **Baseline Profile escrito à mão** (`app/src/main/baseline-prof.txt`, regras curinga para as classes do app) + os perfis que as bibliotecas já trazem. O caminho oficial (Macrobenchmark gerando o perfil) **não é viável aqui**: exige Android 13+ ou aparelho com root, e a TV é Android 9 sem root. Um emulador de TV com Android 13+ poderia gerar um perfil mais preciso no futuro.
6. **Janela inicial com o esqueleto da tela** (`res/drawable/fundo_inicio.xml`): o Android desenha isso no instante do Home, antes do app carregar. Isso melhora a *percepção*; o TotalTime medido não muda.
7. Compilação AOT: `scripts/instalar-versao` abre o app uma vez e roda `cmd package compile -m speed-profile` **só no nosso pacote**. Sem isso, logo após instalar, a abertura leva ~3,4 s até a TV otimizar o app sozinha (quando fica ociosa).

## 9. Versões, releases e chaves

- **APKs fora do git**: o APK embute a chave da football-data (via `BuildConfig`), então versionar o binário vazaria a chave. Ficam em `releases/` (somente leitura, nunca apagar); o git guarda o código, o `CHANGELOG.md` e as tags `vX.Y.Z`.
- **Assinatura**: `keystore/para-voce-release.jks` + `keystore.properties` (ambos fora do git), gerados localmente. **Faça backup dos dois**: sem eles não dá para atualizar o app instalado sem desinstalar (o que zera os favoritos).
- `versionCode` derivado de `versao` em `app/build.gradle.kts` (1.2.3 → 10203).

## 10. Backup e scripts

- `dumpsys package preferred-activities` (pedido na especificação) **não é um argumento válido no Android 9** e gera o dump completo do PackageManager (~30 MB). Foi mantido no backup original e complementado com `dumpsys package preferred` / `preferred-xml` (resultado: **nenhuma atividade preferida** — o launcher Google é escolhido só pela prioridade).
- O primeiro `adb pull` do APK do launcher falhou por um bug do script (caminho do Git Bash passado ao adb.exe do Windows). Corrigido e o APK foi acrescentado ~5 min depois, antes de qualquer alteração na TV; o `MANIFEST.md` registra isso numa seção "Complemento".
- `ativar-launcher` usa `pm disable-user --user 0` (reversível) só no pacote de launcher registrado no backup, e desfaz sozinho se o Home não for para o nosso app.
- `restaurar-original` usa `pm default-state` (volta exatamente ao estado "padrão" do backup, `enabled=0`), com `pm enable` de reserva; se o Home ainda não for o original, usa `cmd package set-home-activity`.
- `instalar-versao`: numa TV de fábrica (build "user") o Android **não permite instalar versão mais antiga por cima** de um app não depurável. Voltar versão exige desinstalar (perde os favoritos); se o app for o launcher ativo, o script orienta restaurar o original antes.
- Medição: a TCL **reinicia em segundo plano o processo do último app usado** logo após um `force-stop` (e grava `persist.tcl.standby.processName`); por isso `medir-abertura` usa `am start -S`. Esse comportamento é da TV (acontece com qualquer app).

## 11. Fase 2 — Filmes e Séries (TMDB)

- "Em alta no Brasil" = `/discover/movie` e `/discover/tv` ordenados por popularidade e filtrados por
  **disponibilidade em streaming no Brasil** (`watch_region=BR`, assinatura/grátis/anúncios). Escolhi isso em vez de
  `/trending` (que é global) para que todo título tenha onde ser aberto.
- Clique: `/{movie|tv}/{id}/watch/providers` → provedores do BR (assinatura primeiro) → primeiro app **instalado**.
  Verifiquei na TV quais apps aceitam busca por link: **só o YouTube** (`youtube.com/results?search_query=`) — ele abre
  direto na busca. Netflix só aceita links com o ID dela (a TMDB não fornece) e Prime/Globoplay/Disney+ não têm busca
  por link verificada; para eles o app abre na tela inicial e um aviso mostra o nome para buscar.
- A chave pode ser a "API Key" v3 (32 caracteres, vai como `api_key=`) ou o "Read Access Token" v4 (`eyJ...`, vai no
  cabeçalho `Authorization`). **Não havia chave da TMDB**, então a integração real **não foi testada**; a conversão do
  JSON, a ordem dos provedores e o mapeamento provedor → app têm testes unitários, e o estado vazio foi conferido na TV.
- Atribuição exigida pela TMDB exibida no rodapé das abas.
- Os pôsteres usam o tamanho `w185` (o mais próximo dos ~172 px exibidos).

## 12. Botão "Programar" (1.2.0)

- Abre *Configurações → Preferências do dispositivo → Protetor de tela*, onde fica o **Temporizador** (pedido do
  usuário: "a forma de programar é em protetor de tela, temporizador").
- Nesta TV a intent padrão `Settings.ACTION_DREAM_SETTINGS` **não** tem atividade; a tela só abre pelo componente
  explícito (exportado) `com.android.tv.settings/.device.display.daydream.DaydreamActivity`. A intent padrão e as
  Configurações gerais ficam como reserva. Não é possível abrir já dentro do item "Temporizador" (é um sub-item da tela).
- Testados e descartados: o broadcast `com.tcl.action.sleep` (receptor da TCL registra mas não faz nada fora do app de
  TV) e a "Lista de programação" da TCL (`com.tcl.tv.action.SCHEDULE`, que se fecha sozinha fora do app de TV).

## 13. Observações sobre a TV

- O launcher Google, parado na tela, desenhou 41 frames em 15 s (95% com engasgo), usa ~76 MB de PSS + 12 MB de swap e ~2,7% de CPU. Provável causa de boa parte da lentidão.
- A loja da TCL (`com.tcl.appmarket2`) registra no log que envia a um servidor da TCL cada app instalado (inclusive este). É comportamento da TV, não do nosso app.
- Durante o desenvolvimento, o app de IPTV **UniTV apareceu no dock sem ação minha** e os registros de entrada mostraram teclas com ritmo de controle físico — provavelmente alguém usou a TV com o app aberto. Mantive o UniTV no dock (remova pelo lápis, se quiser).
