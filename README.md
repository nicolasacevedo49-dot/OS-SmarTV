# Para você — launcher leve para a TV TCL (Android TV 9)

Tela inicial personalizada e rápida para a TV TCL "UnionTV": jogos do São Paulo, dock de apps favoritos,
todos os apps, atalhos de Entradas/HDMI, Wi-Fi, Configurações e Programar (temporizador), e filmes e séries em alta no Brasil.

![Tela inicial na TV](docs/screens/etapa-9-botao-programar.png)

- Versão atual: **1.2.0** — instalada na TV e funcionando **como app comum** (o launcher original continua ativo
  até você rodar `scripts/ativar-launcher`).
- Desempenho medido na TV: abertura a frio ~1,4–1,5 s; parado, não desenha nada nem usa CPU
  (o launcher original desenha o tempo todo). Ver [`docs/PERFORMANCE.md`](docs/PERFORMANCE.md).
- **Se algo der errado com a TV: [`docs/EMERGENCIA.md`](docs/EMERGENCIA.md).**

---

## 1. Antes de tudo: segurança da TV

- `backups/original/` guarda o retrato da TV **antes** de qualquer mudança (pacotes, launcher, configurações,
  propriedades e o APK do launcher original), com `MANIFEST.md` e checksums. É somente leitura e fica fora do git.
  Não apague.
- Nenhum script altera a TV sem você pedir. Os que alteram (`ativar-launcher`, `restaurar-original`) pedem
  confirmação e só mexem no launcher (desativar/reativar) e no nosso app.
- **Teste de reinício (24/10/2026): depois de `adb reboot`, o ADB pela rede voltou sozinho em ~45 s, sem pedir
  autorização de novo.** Ou seja, mesmo com tela preta o computador consegue restaurar a TV.

## 2. Requisitos (computador)

- Windows com **JDK 17 ou mais novo** (aqui foi usado o JDK 21 em `C:\Program Files\Java\jdk-21.0.10`) e o
  **Android SDK** (Android Studio instala; o `adb` fica em `%LOCALAPPDATA%\Android\Sdk\platform-tools`).
- TV e computador na mesma rede. IP da TV: **192.168.15.6** (outro IP: defina `TV_IP` antes dos scripts).
- Na primeira conexão a TV pede autorização ("Permitir depuração USB?") — aceite com **"Sempre permitir"**.

## 3. Configurar as chaves (`local.properties`, fora do git)

```properties
sdk.dir=C:/Users/jeffo/AppData/Local/Android/Sdk
FOOTBALL_API_KEY=...            # football-data.org (jogos do São Paulo)
# FOOTBALL_API_PROVIDER=api-football   # opcional: usar a API-Football (api-sports.io) em vez da football-data
TMDB_API_KEY=...                # fase 2: themoviedb.org (chave v3 ou token v4 "eyJ...")
# TRANSMISSOES_URL=https://...  # opcional: transmissoes.json remoto
```

- Sem `FOOTBALL_API_KEY`, a aba SPFC mostra **jogos de exemplo** (com aviso na tela).
- Sem `TMDB_API_KEY`, as abas Filmes/Séries explicam como configurar.
- As chaves vão compiladas dentro do APK (por isso os APKs não vão para o git). Nunca as escreva em código ou commits.
- Depois de mudar o `local.properties`, gere e instale o app de novo (seções 4 e 5).

## 4. Compilar

```powershell
cd "C:\Users\jeffo\Downloads\projeto SmarTV"
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10'
.\gradlew.bat assembleRelease      # APK em app\build\outputs\apk\release\app-release.apk
.\gradlew.bat test                 # testes unitários (11)
```

**Assinatura**: o release é assinado com `keystore\para-voce-release.jks`, cujas senhas estão em
`keystore.properties` (os dois fora do git, gerados por mim neste computador). **Faça backup desses dois arquivos**
— sem eles não dá para instalar atualizações por cima (seria preciso desinstalar, e os favoritos voltam ao padrão).
Sem `keystore.properties` o build usa a chave de debug.

### Gerar uma versão nova (release)
1. Aumente `val versao = "X.Y.Z"` em `app/build.gradle.kts`.
2. Escreva o que mudou no `CHANGELOG.md`.
3. `.\gradlew.bat salvarRelease` → cria `releases\para-voce-vX.Y.Z.apk` (recusa sobrescrever uma versão existente).
4. `git commit` e `git tag -a vX.Y.Z -m "..."`.

Nunca apague APKs antigos de `releases\` (eles ficam somente leitura): são o seu caminho de volta.

## 5. Instalar na TV (e voltar versões)

```powershell
.\scripts\checar-tv.ps1              # testa a conexão e mostra qual launcher está ativo (só leitura)
.\scripts\instalar-versao.ps1 1.2.0  # instala releases\para-voce-v1.2.0.apk e otimiza o app
.\scripts\instalar-versao.ps1        # lista as versões disponíveis
```

- O script abre o app uma vez e roda a compilação otimizada **só do nosso app** (sem isso, a primeira abertura após
  instalar leva ~3,4 s em vez de ~1,5 s).
- **Voltar para uma versão mais antiga**: a TV (build de fábrica) não aceita instalar versão mais antiga por cima;
  o script oferece desinstalar antes (favoritos voltam ao padrão). Se o app for o launcher ativo, faça na ordem:
  `restaurar-original` → `instalar-versao <versão>` → `ativar-launcher`.
- No Git Bash, todos os scripts existem também em `.sh` (`bash scripts/instalar-versao.sh 1.1.0`).
- Se o PowerShell bloquear scripts: `Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass`.

## 6. Ativar como tela inicial (launcher)

Leia antes o [`docs/EMERGENCIA.md`](docs/EMERGENCIA.md) e **confirme o procedimento de reset de fábrica do seu modelo**.

```powershell
.\scripts\ativar-launcher.ps1
```

O script só age se: o backup original existe e está completo, o app está instalado e **abre de verdade** naquele
momento (e continua aberto após 6 s). Então pede `SIM` e **desativa** (não remove) o launcher do Google com
`pm disable-user`. Se o Home não passar para o "Para você", ele desfaz sozinho.

Por que desativar: o launcher do Google tem prioridade de sistema; enquanto estiver ativo, o Home sempre vai para ele.

## 7. Restaurar a TV ao original

```powershell
.\scripts\restaurar-original.ps1                 # reativa o launcher original (e qualquer pacote desativado)
.\scripts\restaurar-original.ps1 --remover-app   # idem, e desinstala o "Para você"
```

No fim ele compara a TV com `backups\original\` e imprime "estado IDÊNTICO ao backup no que importa".

## 8. Editar os canais de transmissão dos jogos

Arquivo: `app\src\main\assets\transmissoes.json`

```json
{ "jogos": [
  { "data": "2026-10-28", "adversario": "Bahia", "canais": ["Premiere", "Globo", "Globoplay", "Ge TV"] }
] }
```

- `data` = dia do jogo no horário de Brasília (AAAA-MM-DD); `adversario` = nome do outro time (com ou sem acento).
- Jogo sem item aparece como "Transmissão a confirmar".
- Os 3 itens que vieram no arquivo foram copiados da imagem de referência — **confira**.
- Depois de editar: `.\gradlew.bat salvarRelease` (com versão nova) e `instalar-versao`.
  Para não precisar recompilar, publique o JSON em algum lugar e use `TRANSMISSOES_URL` (seção 3).
- Clicar no card do jogo abre o app do primeiro canal instalado (Premiere/Globo → Globoplay; Ge TV → YouTube…).

## 9. Usando na TV

- **Setas**: navegam; o elemento focado cresce um pouco e ganha borda branca. **OK** abre.
- **Abas** (SPFC, Explorar, Filmes, Séries): trocam ao passar o foco. **Cima** a partir do conteúdo volta para as abas.
- **Botões do topo**: Entradas (HDMI — abre o seletor de fontes da TCL), Wi-Fi, Configurações e
  **Programar** (cronômetro — abre Configurações → Protetor de tela, onde fica o **Temporizador**).
- **Lápis** no fim do dock: editar favoritos — OK num favorito para mover/remover; na grade de baixo, OK põe/tira
  do dock (✓ = já está no dock).
- **Home**: volta para a aba SPFC. **Voltar**: volta para a aba SPFC (como launcher, não fecha).

## 10. Organização do código

```
app/src/main/java/br/com/paravoce/launcher/
  MainActivity.kt, ParaVoceApp.kt, AppContainer.kt (injeção de dependências manual)
  data/apps/         apps instalados, banners (cache em disco), abrir apps
  data/favoritos/    dock (DataStore)
  data/jogos/        modelo, football-data.org, API-Football, exemplos, cache (JogosRepository)
  data/transmissoes/ transmissoes.json (assets ou URL)
  data/titulos/      TMDB (fase 2)
  data/sistema/      atalhos (Entradas/Wi-Fi/Configurações), canal/serviço → app
  ui/tema, ui/comum  cores, textos, ícones, superfície focável, relógio, escudo
  ui/inicio, ui/spfc, ui/explorar, ui/dock, ui/titulos   telas
scripts/   .sh e .ps1 (ver acima) + medir-abertura.sh
docs/      DEVICE.md, PERFORMANCE.md, EMERGENCIA.md, screens/
```

Para trocar uma fonte de dados, implemente a interface (`JogosRepository`, `FonteJogos`, `AppsRepository`,
`TitulosRepository`…) e troque em `AppContainer.kt`. Decisões e motivos: [`DECISIONS.md`](DECISIONS.md).

---

## Resumo final (24/10/2026)

### Pronto
- **Etapa 0**: `backups/original/` completo (com o APK do launcher original), `MANIFEST.md` com sha256, somente leitura.
  Um snapshot do estado final em `backups/snapshots/2026-10-24-2155/` — igual ao original no que importa
  (mesmo launcher, nada desativado, nenhuma preferência; único pacote novo: o nosso app).
- **MVP (1.0.x)** instalado e testado na TV: aba SPFC com dados reais da football-data.org, dock com editor,
  Explorar, Entradas/HDMI (seletor da TCL), Wi-Fi, Configurações, relógio, logo, foco/navegação por D-pad, modo offline.
- **Fase 2 (1.1.0)**: abas Filmes e Séries (TMDB) — testadas com a chave real na 1.2.0 (pôsteres carregam; clicar
  abre o app de streaming onde o título está, ex.: Prime Video).
- **1.2.0**: botão Programar (temporizador), testado na TV.
- Releases `1.0.0`, `1.0.1`, `1.1.0`, `1.2.0` em `releases/` com tags git; scripts `.sh` e `.ps1`; 11 testes unitários.
- Desempenho: abertura ~1,4–1,5 s (meta ~1,5 s); navegação fluida nos cards/dock; troca de aba sem travadas longas.
- **Teste de reinício: OK** — ADB voltou sozinho em ~45 s, sem nova autorização.

### Pendente / atenção
- **A chave da football-data responde de forma intermitente** (`HTTP 400 "Your API token is invalid"` em ~50% das
  chamadas, ainda 2,5 h depois de criada). O app tenta até 5 vezes e usa o cache; mesmo assim, vale conferir a conta
  em football-data.org (e-mail confirmado?) ou gerar uma chave nova.
- **Copa do Brasil, Libertadores e Sul-Americana não aparecem**: o plano gratuito da football-data só cobre o
  Brasileirão. A alternativa `FOOTBALL_API_PROVIDER=api-football` está implementada mas **não testada** (sem chave).
- "AO VIVO" com placar não pôde ser visto na TV (não houve jogo durante o desenvolvimento); a lógica tem teste unitário.
- `transmissoes.json`: os 3 itens vieram da imagem de referência — confira.
- Durante o desenvolvimento, alguém aparentemente usou a TV: o app **UniTV** foi adicionado ao dock sem ação minha.
  Deixei como está (remova pelo lápis se quiser).
- Por um erro meu de mascaramento, a `FOOTBALL_API_KEY` apareceu **uma vez** na saída do terminal desta sessão de
  desenvolvimento (não está em nenhum arquivo, log ou commit). Se preferir, gere uma chave nova.
- Ativar o launcher (`ativar-launcher`) e restaurar (`restaurar-original`) **não foram executados** — são com você.
  A parte de leitura/comparação deles foi testada (é a mesma do `checar-tv`, rodado em `.sh` e `.ps1`).

### Próximos passos sugeridos
1. Confirmar o reset de fábrica do seu modelo; depois rodar `.\scripts\ativar-launcher.ps1` e usar por alguns dias.
2. Resolver a chave da football-data (ou trocar por API-Football paga, se quiser as copas).
3. Hospedar o `transmissoes.json` (ex.: um Gist) e usar `TRANSMISSOES_URL` para editar sem recompilar.
4. Opcional: gerar um Baseline Profile com Macrobenchmark num emulador Android TV 13+ para ganhar mais alguns ms.
