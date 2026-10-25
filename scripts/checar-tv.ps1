# Testa a conexão ADB com a TV e mostra qual launcher está ativo. SOMENTE LEITURA.
# Uso: .\scripts\checar-tv.ps1        (outro IP: $env:TV_IP='192.168.x.y'; .\scripts\checar-tv.ps1)
. "$PSScriptRoot\lib\comum.ps1"

Write-Host '== Conexão'
if (-not (Connect-Tv)) {
    Write-Host 'Dica: na TV, Configurações > Preferências do dispositivo > Sobre: confira o IP; e aceite o pedido de depuração.'
    exit 1
}
$modelo = Invoke-TvShell getprop ro.product.model
$android = Invoke-TvShell getprop ro.build.version.release
Write-Host "[OK]  ADB conectado em $Tv ($modelo, Android $android)"

Write-Host '== Launcher'
$ativo = Get-LauncherAtivo
Write-Host "Ativo agora (botão Home): $ativo"
if ($ativo.Split('/')[0] -eq $PacoteApp) { Write-Host '  -> o Para você É o launcher' }
else { Write-Host '  -> o Para você NÃO é o launcher (funciona como app comum)' }

if (Test-Path (Join-Path $BackupOriginal 'home-resolve-activity.txt')) {
    $original = Get-LauncherOriginalPacote
    $estado = if (@(Get-Pacotes -d) -contains $original) { 'DESATIVADO' } else { 'ativo' }
    Write-Host "Launcher original (do backup): $original - $estado"
}

Write-Host '== App Para você'
if (Test-AppInstalado) {
    $versao = (Invoke-TvShell dumpsys package $PacoteApp | Where-Object { $_ -match '^\s*versionName=' } | Select-Object -First 1) -replace '^\s*versionName=', ''
    Write-Host "Instalado: versão $versao"
} else {
    Write-Host 'Não instalado'
}

if (Test-Path $BackupOriginal) {
    Write-Host ''
    Compare-ComBackup | Out-Null
}
