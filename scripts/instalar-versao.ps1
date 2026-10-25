# Instala na TV uma versão do app salva em releases\ (para atualizar ou voltar versão).
# Uso: .\scripts\instalar-versao.ps1 1.0.0      (ou v1.0.0)
#      .\scripts\instalar-versao.ps1            (lista as versões disponíveis)
. "$PSScriptRoot\lib\comum.ps1"

function Show-Versoes {
    Write-Host 'Versões em releases\:'
    Get-ChildItem (Join-Path $Raiz 'releases') -Filter 'para-voce-v*.apk' -ErrorAction SilentlyContinue |
        ForEach-Object { Write-Host ('  ' + ($_.BaseName -replace '^para-voce-v', '')) }
}

$versao = if ($args.Count -gt 0) { "$($args[0])" -replace '^v', '' } else { '' }
if (-not $versao) { Show-Versoes; exit 1 }
$apk = Join-Path $Raiz "releases\para-voce-v$versao.apk"
if (-not (Test-Path $apk)) { Write-Host "Não achei $apk"; Show-Versoes; exit 1 }

if (-not (Connect-Tv)) { exit 1 }
Write-Host "Instalando $(Split-Path $apk -Leaf)..."
$saida = Invoke-AdbTv install -r -d $apk
if (-not ($saida -match '^Success')) {
    if ($saida -match 'VERSION_DOWNGRADE') {
        # Em TV de fábrica (build "user") o Android não deixa instalar versão mais antiga por cima.
        if ((Get-LauncherAtivo).Split('/')[0] -eq $PacoteApp) {
            Write-Host 'Para voltar a uma versão ANTERIOR é preciso desinstalar o app atual, mas ele é o launcher ativo agora.'
            Write-Host "Faça nesta ordem: .\scripts\restaurar-original.ps1  ->  .\scripts\instalar-versao.ps1 $versao  ->  .\scripts\ativar-launcher.ps1"
            exit 1
        }
        Write-Host 'Versão mais antiga que a instalada: é preciso desinstalar antes (os favoritos do dock voltam ao padrão).'
        $r = Read-Host "Digite SIM para desinstalar e instalar a $versao"
        if ($r -cne 'SIM') { Write-Host 'Cancelado.'; exit 1 }
        Invoke-AdbTv uninstall $PacoteApp | Out-Null
        $saida = Invoke-AdbTv install $apk
    }
}
if (-not ($saida -match '^Success')) { Write-Host 'ERRO na instalação:'; $saida | ForEach-Object { Write-Host $_ }; exit 1 }
Write-Host '[OK]  Instalado.'
Wait-Tv | Out-Null

# Abre uma vez (o app grava o perfil de otimização) e compila o NOSSO app para abrir mais rápido.
Invoke-TvShell am start -W -n $AtividadeApp | Out-Null
Start-Sleep -Seconds 10
if ((Invoke-TvShell cmd package compile -m speed-profile -f $PacoteApp) -match 'Success') { Write-Host '[OK]  App otimizado (compilação AOT).' }
$v = (Invoke-TvShell dumpsys package $PacoteApp | Where-Object { $_ -match '^\s*versionName=' } | Select-Object -First 1) -replace '^\s*versionName=', ''
Write-Host "Versão na TV: $v"
