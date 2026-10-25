# Plano de emergência — como voltar a TV ao normal

Use este guia se, **depois de ativar o "Para você" como tela inicial**, a TV ficar com a tela preta, travando,
ou se a tela inicial simplesmente não aparecer.

> **Calma: nada foi apagado.** O launcher original da TV (o do Google) só foi *desativado*, não removido.
> Voltar ao normal é reativá-lo — o computador faz isso em menos de 1 minuto.

---

## Resultado do teste de reinício (feito em 24/10/2026)

**A TV voltou a aceitar o computador sozinha depois de reiniciar, sem pedir autorização de novo.**
Reiniciei a TV pelo computador (`adb reboot`); cerca de 45 segundos depois a conexão voltou na mesma porta (5555),
já autorizada. Ou seja: mesmo que a tela fique preta, o computador continua conseguindo consertar a TV.

Isso vale enquanto **as duas coisas abaixo** forem verdade (se alguma mudar, refaça o teste antes de ativar):
- o computador é o mesmo em que você clicou "Sempre permitir" na TV;
- a TV continua com o mesmo IP: **192.168.15.6** (se o roteador der outro IP para ela, veja o passo 3).

---

## Passo 1 — Antes de tudo (sem computador)

1. Espere 1 minuto (logo depois de ligar, a TV às vezes demora para mostrar a tela inicial).
2. Aperte o botão **Home** (casinha) do controle.
3. Se não resolver: **tire a TV da tomada**, espere 30 segundos e ligue de novo.

## Passo 2 — Restaurar pelo computador (Windows)

1. No computador, abra a pasta do projeto (`projeto SmarTV`).
2. Clique com o botão direito num espaço vazio da pasta e escolha **"Abrir no Terminal"**
   (ou abra o PowerShell e digite `cd "C:\Users\jeffo\Downloads\projeto SmarTV"`).
3. Primeiro, confira se o computador enxerga a TV:
   ```powershell
   .\scripts\checar-tv.ps1
   ```
   Deve aparecer `[OK]  ADB conectado`. Se aparecer "ERRO", vá para o **Passo 3**.
4. Volte a TV ao original:
   ```powershell
   .\scripts\restaurar-original.ps1
   ```
   No fim deve aparecer: **"RESULTADO: estado IDÊNTICO ao backup"**. A TV volta a abrir no launcher do Google.
5. Se ainda assim estiver estranho, rode de novo removendo o app:
   ```powershell
   .\scripts\restaurar-original.ps1 --remover-app
   ```

> Se o Windows bloquear o script ("execução de scripts foi desabilitada"), rode antes, na mesma janela:
> `Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass` (vale só para aquela janela).
> No Git Bash, os mesmos comandos existem com `.sh`: `bash scripts/restaurar-original.sh`.

## Passo 3 — O computador não acha a TV

- **TV e computador na mesma rede Wi-Fi?** Confira.
- **O IP da TV mudou?** Veja no app do seu roteador a lista de aparelhos conectados (procure "TCL" ou "Android").
  Depois rode, trocando pelo IP novo:
  ```powershell
  $env:TV_IP = '192.168.15.XX'; .\scripts\restaurar-original.ps1
  ```
- **A TV mostra uma janela "Permitir depuração USB?"** — aperte OK no controle (marque "Sempre permitir").
  Essa janela é do sistema e aparece mesmo com a tela inicial quebrada.
- Ainda não deu? Tire a TV da tomada por 30 s, ligue e tente o Passo 2 de novo.

## Passo 4 — Último recurso: restaurar a TV de fábrica

O reset de fábrica **sempre** devolve a TV ao estado original (o launcher do Google é parte do sistema e volta junto),
mas **apaga tudo**: apps instalados, contas (Google, Netflix…), redes Wi-Fi e configurações.

- **Pelo menu**, se você conseguir chegar nas Configurações: normalmente em
  *Configurações → Preferências do dispositivo → Redefinir*.
  Dica: o computador consegue abrir as Configurações mesmo com a tela inicial quebrada:
  `adb shell am start -a android.settings.SETTINGS`.
- **Sem menu nenhum** (modo de recuperação): o procedimento muda de modelo para modelo
  (geralmente envolve segurar o botão físico de energia da TV enquanto liga na tomada).

> ⚠️ **Antes de ativar o launcher, confirme no manual ou no suporte da TCL o procedimento exato de reset de fábrica
> do SEU modelo** (o sistema se identifica como "UnionTV", plataforma Realtek RTD2841). Não segui nenhum
> procedimento de recuperação aqui — ele não foi testado.

---

## O que NÃO fazer

- Não desinstale nem "limpe dados" do launcher do Google — só os scripts deste projeto mexem nele, e só desativando/reativando.
- Não apague a pasta `backups/original/`: é ela que diz ao `restaurar-original` como a TV era.
