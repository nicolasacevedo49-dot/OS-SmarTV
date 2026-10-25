# Funções compartilhadas pelos scripts .ps1 (carregado com: . "$PSScriptRoot\lib\comum.ps1").
# Nada aqui altera o estado da TV: só localiza o adb e faz leituras.
# Compatível com o Windows PowerShell 5.1 (o que já vem no Windows).

$ErrorActionPreference = 'Continue'
try { [Console]::OutputEncoding = [System.Text.Encoding]::UTF8 } catch {}

$Raiz = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$TvIp = if ($env:TV_IP) { $env:TV_IP } else { '192.168.15.6' }
$Tv = if ($env:TV) { $env:TV } else { "${TvIp}:5555" }
$PacoteApp = 'br.com.paravoce.launcher'
$AtividadeApp = "$PacoteApp/.MainActivity"
$BackupOriginal = Join-Path $Raiz 'backups\original'

function Find-Adb {
    $cmd = Get-Command adb -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $candidatos = @()
    if ($env:ANDROID_HOME) { $candidatos += Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe' }
    if ($env:ANDROID_SDK_ROOT) { $candidatos += Join-Path $env:ANDROID_SDK_ROOT 'platform-tools\adb.exe' }
    if ($env:LOCALAPPDATA) { $candidatos += Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe' }
    foreach ($c in $candidatos) { if (Test-Path $c) { return $c } }
    return $null
}

$Adb = Find-Adb
if (-not $Adb) {
    Write-Host 'ERRO: adb não encontrado. Instale o Android platform-tools ou defina ANDROID_HOME.'
    exit 1
}

# Roda o adb sem que mensagens no stderr virem exceção (comportamento do PowerShell 5.1).
function Invoke-Adb {
    $anterior = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    $saida = & $Adb @args 2>&1 | ForEach-Object { "$_".TrimEnd("`r") }
    $ErrorActionPreference = $anterior
    return $saida
}

# adb apontando sempre para a TV (nunca para outro aparelho conectado).
function Invoke-AdbTv { Invoke-Adb -s $Tv @args }

# Executa um comando no shell da TV.
function Invoke-TvShell { Invoke-Adb -s $Tv shell @args }

function Connect-Tv {
    Invoke-Adb connect $Tv | Out-Null
    $estado = (Invoke-Adb -s $Tv get-state | Select-Object -Last 1)
    if ($estado -ne 'device') {
        Write-Host "ERRO: TV $Tv não está acessível pelo ADB (estado: $estado)."
        Write-Host '      Verifique se a TV está ligada, na mesma rede, e aceite o pedido de autorização na tela.'
        return $false
    }
    return $true
}

# Espera a conexão voltar (o ADB por Wi-Fi às vezes cai alguns segundos, ex.: logo após instalar).
function Wait-Tv {
    for ($i = 0; $i -lt 15; $i++) {
        if (Connect-Tv 6>$null) { return $true }
        Start-Sleep -Seconds 2
    }
    return (Connect-Tv)
}

# Componente (pacote/atividade) que responde ao botão HOME agora.
function Get-LauncherAtivo {
    Invoke-TvShell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | Select-Object -Last 1
}

# Nomes de pacotes (ordenados) para as flags do "pm list packages" (ex.: '-d' = desativados).
function Get-Pacotes {
    Invoke-TvShell pm list packages @args |
        Where-Object { $_ -like 'package:*' } |
        ForEach-Object { ($_ -replace '^package:', '') -replace '.*=', '' } |
        Sort-Object -Unique
}

function Get-LauncherOriginalComponente {
    (Get-Content (Join-Path $BackupOriginal 'home-resolve-activity.txt') | Select-Object -Last 1).Trim()
}
function Get-LauncherOriginalPacote { (Get-LauncherOriginalComponente).Split('/')[0] }

function Test-AppInstalado { (Invoke-TvShell pm list packages $PacoteApp) -contains "package:$PacoteApp" }

function Get-PacotesDoBackup {
    Get-Content (Join-Path $BackupOriginal 'packages-all.txt') |
        Where-Object { $_ -like 'package:*' } |
        ForEach-Object { ($_ -replace '^package:', '') -replace '.*=', '' } |
        Sort-Object -Unique
}

# Pacotes que estavam ATIVOS no backup (todos menos os desativados).
function Get-PacotesAtivosNoBackup {
    $desativados = @(Get-Content (Join-Path $BackupOriginal 'packages-disabled.txt') | ForEach-Object { $_ -replace '^package:', '' })
    Get-PacotesDoBackup | Where-Object { $desativados -notcontains $_ }
}

# Compara o estado atual da TV com o backup e imprime um relatório. Retorna $true se idêntico no que importa.
function Compare-ComBackup {
    if (-not (Test-Path $BackupOriginal)) { Write-Host "Sem backup em $BackupOriginal."; return $false }
    $ok = $true
    $data = (Get-Content (Join-Path $BackupOriginal 'MANIFEST.md') | Where-Object { $_ -like 'Data: *' } | Select-Object -First 1) -replace '^Data: ', ''
    Write-Host "== Comparação com o backup original ($data)"

    $orig = Get-LauncherOriginalComponente
    $atual = Get-LauncherAtivo
    if ($orig -eq $atual) { Write-Host "[OK]  Launcher ativo: $atual (igual ao original)" }
    else { Write-Host "[DIF] Launcher ativo: $atual (original: $orig)"; $ok = $false }

    $desativadosAgora = @(Get-Pacotes -d)
    $reativar = @(Get-PacotesAtivosNoBackup | Where-Object { $desativadosAgora -contains $_ })
    if ($reativar.Count -eq 0) { Write-Host '[OK]  Nenhum pacote que estava ativo no backup está desativado agora' }
    else { Write-Host '[DIF] Pacotes ativos no backup e DESATIVADOS agora:'; $reativar | ForEach-Object { Write-Host "        - $_" }; $ok = $false }

    $agora = @(Get-Pacotes)
    $doBackup = @(Get-PacotesDoBackup)
    $sumidos = @($doBackup | Where-Object { $agora -notcontains $_ })
    if ($sumidos.Count -eq 0) { Write-Host '[OK]  Todos os pacotes do backup continuam instalados' }
    else { Write-Host '[DIF] Pacotes do backup que não estão instalados agora:'; $sumidos | ForEach-Object { Write-Host "        - $_" }; $ok = $false }

    $novos = @($agora | Where-Object { $doBackup -notcontains $_ })
    if ($novos.Count -eq 0) { Write-Host '[OK]  Nenhum pacote novo desde o backup' }
    else { Write-Host '[INFO] Pacotes instalados depois do backup (não afetam o sistema):'; $novos | ForEach-Object { Write-Host "        - $_" } }

    if ($ok) { Write-Host 'RESULTADO: estado IDÊNTICO ao backup no que importa (launcher e pacotes do sistema).' }
    else { Write-Host 'RESULTADO: há DIFERENÇAS em relação ao backup (veja as linhas [DIF]).' }
    return $ok
}
