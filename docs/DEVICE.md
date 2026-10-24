# Aparelho alvo

Levantado em 24/10/2026 via ADB (somente leitura). Os arquivos brutos estão em `backups/original/` (fora do git).

| Item | Valor | Comando |
|---|---|---|
| Fabricante / modelo | TCL / UnionTV (`TCL/UnionTV/UnionTV:9/PPR2.180905.006.A1`) | `getprop ro.build.fingerprint` |
| Android | 9 (API 28), patch de segurança 2020-09-05 | `getprop ro.build.version.*` |
| SoC | Realtek RTD2841 (`rtd284x`) | `getprop ro.hardware` |
| ABI | `armeabi-v7a` (32-bit; lista: `armeabi-v7a,armeabi`) | `getprop ro.product.cpu.abi` |
| RAM total | 1.437.400 kB (~1,4 GB); ~425 MB disponíveis com o launcher padrão rodando | `cat /proc/meminfo` |
| Swap (zram) | 1 GB | `cat /proc/meminfo` |
| Aparelho de pouca RAM | `ro.config.low_ram=true` | `getprop` |
| Heap por app | `heapgrowthlimit=128m`, `heapsize=174m` | `getprop dalvik.vm.*` |
| Resolução | 1280×720 px | `wm size` |
| Densidade | 213 dpi (tvdpi, fator 1,33) → **~960×540 dp** | `wm density` |
| OpenGL ES | 2.0 (`ro.opengles.version=131072`) | `getprop` |
| Launcher atual | `com.google.android.tvlauncher/.MainActivity` (Google TV Launcher, atualizado pela Play Store, prioridade 2) | `cmd package resolve-activity ... HOME` |
| Outros candidatos a HOME | `com.tcl.keycustomfunctionservice/.FallbackHome` (prioridade −999) e `com.android.tv.settings/.system.FallbackHome` (−1000) | `cmd package query-activities ... HOME` |
| Atividades preferidas | Nenhuma (o HOME é decidido só pela prioridade) | `dumpsys package preferred` |

## Calibragem do projeto a partir desses dados

- **960×540 dp** coincide exatamente com o layout de referência; trabalhamos em dp, sem escalonar.
- **32-bit e pouca RAM (`low_ram`)**: o APK inclui só código Kotlin/Java (sem bibliotecas nativas), as imagens são carregadas no tamanho exibido, o cache de imagens em memória fica pequeno (~10% do heap) e não há vídeo, autoplay nem animação longa.
- **OpenGL ES 2.0**: nada de blur em tempo real; o dock usa só transparência.
- **Launcher Google com prioridade 2**: um launcher de terceiros nunca vence por prioridade, por isso `scripts/ativar-launcher` desativa (de forma reversível, com `pm disable-user`) o launcher original. Sem atividade preferida configurada, ao reativar o original ele volta a ser o HOME automaticamente.

## Apps relevantes instalados

| App | Pacote | No dock padrão? |
|---|---|---|
| Netflix | `com.netflix.ninja` | sim |
| YouTube | `com.google.android.youtube.tv` | sim |
| Prime Video | `com.amazon.amazonvideo.livingroom` | sim |
| Spotify | `com.spotify.tv.android` | sim |
| Disney+, Max, Apple TV, Globoplay | não instalados | aparecem sozinhos quando forem instalados |
| Play Store | `com.android.vending` | — |
| TV (sintonizador TCL) | `com.tcl.tv/.TVActivity` | — |

## Entradas / HDMI

- Seletor de fontes da TCL: `com.tcl.sourcemananger/com.tcl.sourcemanager.MainActivity` (sim, "mananger" com dois "n" no nome do pacote), que responde à intent padrão do Android TV `com.android.tv.action.VIEW_INPUTS`.
- O launcher Google também responde a essa intent (`.inputs.InputsPanelActivity`); como ele será desativado, o app chama o seletor da TCL **explicitamente**.
- Entradas de hardware (`dumpsys tv_input`): 4 portas HDMI (hdmi_port 0–3), sintonizador (TDTVInputService), AV e outras, gerenciadas por `com.tcl.tvpassthrough` e `com.tcl.tvinput`.

## Configurações

- `android.settings.SETTINGS` → `com.android.tv.settings/.MainSettings`
- `android.settings.WIFI_SETTINGS` → `com.android.tv.settings/.connectivity.NetworkActivity`
