# Desempenho

Todas as medições foram feitas **na TV** (TCL UnionTV, Android 9, 4× Cortex-A53 a 900 MHz, 1,4 GB de RAM) em
24/10/2026, com build de release (R8/minify), salvo indicação em contrário.

## Como medir (reproduzível)

```bash
scripts/medir-abertura.sh 7      # 7 aberturas a frio + memória
adb logcat -s ParaVoce/Inicio    # etapas da abertura medidas pelo próprio app
```

- **TotalTime** = `am start -S -W` (o Android mede do pedido de abertura até o primeiro frame na tela, incluindo criar o processo).
  Usamos `-S` porque a TCL reinicia em segundo plano o processo do último app usado logo após um `force-stop`
  (ver DECISIONS.md §10); sem isso, a medição sai errada.
- **Primeiro frame** = marcado pelo app (`MarcadorInicio`), em ms desde o início do processo.
- **Memória** = `dumpsys meminfo` (PSS) com o app aberto e carregado.
- **Fluidez** = `dumpsys gfxinfo` durante uma sequência de teclas do D-pad (`input keyevent`).

## Abertura a frio — evolução

| Versão / situação | TotalTime (mediana) | Primeiro frame | Amostras |
|---|---|---|---|
| Esqueleto inicial, **recém-instalado** (código ainda interpretado) | 3,43 s | 2,36 s | 5 |
| Esqueleto inicial, após compilação `speed-profile` | 1,71 s | 1,12 s | 5 |
| + superfície focável leve (sem `Surface` do tv-material) | 1,59 s | 1,10 s | 7 |
| **1.0.0** (+ esqueleto na janela inicial, foco inicial direto) | 1,51 s (1,17–1,97) | 0,98 s | 7 |
| 1.0.0 logo após **reiniciar a TV** (uptime ~100 s, sistema ocupado) | 1,49 / 1,95 / 1,93 s | 0,97–1,45 s | 3 |
| **1.0.1** (abas mantidas montadas) | **1,46 s** (1,29–1,69)¹ | 0,97 s | 7 |

¹ Excluída a primeira medição feita segundos depois da instalação/compilação (2,64 s), com a TV ainda ocupada.

**Meta (< ~1,5 s): atingida na mediana**, com variação de ±0,3 s entre aberturas (a TV tem outros processos
da TCL e do Google rodando). Detalhe importante: **logo depois de instalar uma versão nova** a abertura leva ~3,4 s até
o Android compilar o app; `scripts/instalar-versao` já força essa compilação (só do nosso pacote).

### Para onde vai o tempo (trace `atrace` antes das otimizações)

| Etapa | Tempo |
|---|---|
| Processo até `bindApplication` | ~60 ms |
| `bindApplication` (carregar o APK, Application) | 175 ms |
| `activityStart` (Activity + `setContent`) | 127 ms |
| 1º frame: composição + medida + layout + desenho | 508 ms |
| GPU: criar contexto EGL + 1º desenho + shaders | ~150–400 ms |
| *Em paralelo:* abrir os recursos de **cada app instalado** para ler nome/banner | ~500 ms de CPU |

As otimizações (DECISIONS.md §8) atacaram o último item (cache em disco), a composição (menos estados por elemento,
EmojiCompat desligado, carregamentos adiados) e a percepção (esqueleto desenhado pelo Android antes do app subir).
O custo fixo de criar o processo e inicializar a GPU desta TV (~0,5 s) não depende do app.

## Fluidez da navegação (D-pad) — 1.0.1

| Cenário | Frames | Com engasgo (>16 ms) | p90 | p95 | p99 |
|---|---|---|---|---|---|
| Cards da aba SPFC + dock | 86 | 5,8% | 13 ms | 17 ms | 36 ms |
| 1ª ida ao Explorar (já pré-montado) + grade | 63 | 27% | 21 ms | 23 ms | 65 ms |
| Voltar ao SPFC e ir de novo ao Explorar | 46 | 17% | 25 ms | 36 ms | 44 ms |

Antes da 1.0.1, cada troca de aba destruía e recriava a tela, com um frame de **~300 ms** (p99 = 300–350 ms).
Na grade do Explorar ainda há frames de 20–25 ms (≈ 40–50 fps) durante a rolagem, sem travadas longas.

## App parado na tela (ocioso)

| | Frames desenhados em 15 s | CPU | Memória (PSS) |
|---|---|---|---|
| **Para você** 1.0.0 | **0** | **0%** | ~39 MB (Java 4,4 · nativo 5,8 · código 14 MB) |
| **Para você** 1.0.1 | 0 | 0% | ~49 MB (banners do Explorar pré-montado ficam na memória) |
| Launcher Google (original) | 41 (95% com engasgo) | ~2,7% | ~76 MB + 12 MB em swap |

O relógio só atualiza uma vez por minuto; os jogos só são consultados com a tela visível. Não há serviço, alarme
ou trabalho agendado em segundo plano.

## Tamanho

- APK de release: **2,7 MB** (R8 + `shrinkResources`; sem bibliotecas nativas próprias).
- Imagens: banners dos apps desenhados no tamanho exato do tile (ex.: 128×72 px) e guardados em PNG no cache;
  escudos carregados pelo Coil no tamanho exibido (cache de memória limitado a 10% do heap, disco 20 MB).

## Baseline Profile

O Macrobenchmark (que gera o perfil automaticamente) exige Android 13+ ou root — esta TV tem Android 9 sem root.
Usei um perfil escrito à mão com regras curinga para as classes do app (`app/src/main/baseline-prof.txt`), somado aos
perfis que o Compose e as demais bibliotecas já trazem. Na tabela acima, "recém-instalado" (3,4 s) vs.
`speed-profile` (1,7 s) mostra o efeito de ter o código compilado.
