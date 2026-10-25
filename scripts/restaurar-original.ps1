# Volta a TV ao estado do backup (backups\original\):
#   1. reativa todo pacote que estava ativo no backup e agora está desativado;
#   2. reinstala (para o usuário) apps de sistema do backup que sumiram, quando possível;
#   3. com --remover-app, desinstala o Para você;
#   4. garante que o launcher padrão é o original;
#   5. imprime um relatório comparando com o backup.
# Uso: .\scripts\restaurar-original.ps1 [--remover-app]
. "$PSScriptRoot\lib\comum.ps1"
$remover = ($args -contains '--remover-app') -or ($args -contains '-RemoverApp')
foreach ($a in $args) {
    if ($a -notin '--remover-app', '-RemoverApp') { Write-Host "Opção desconhecida: $a (use --remover-app)"; exit 1 }
}

if (-not (Test-Path (Join-Path $BackupOriginal 'home-resolve-activity.txt'))) {
    Write-Host 'ERRO: backups\original\ não encontrado. Sem ele não sei qual é o estado original.'
    Write-Host '      Último recurso: reset de fábrica (ver docs\EMERGENCIA.md).'
    exit 1
}
if (-not (Connect-Tv)) { exit 1 }
$originalComp = Get-LauncherOriginalComponente

Write-Host '== 1/4 Pacotes desativados que estavam ativos no backup'
$desativados = @(Get-Pacotes -d)
$reativar = @(Get-PacotesAtivosNoBackup | Where-Object { $desativados -contains $_ })
if ($reativar.Count -eq 0) { Write-Host '  nenhum' }
foreach ($p in $reativar) {
    Invoke-TvShell pm default-state --user 0 $p | Out-Null
    # Alguns apps vêm desativados de fábrica: se continuar desativado, força "ativo".
    if (@(Get-Pacotes -d) -contains $p) { Invoke-TvShell pm enable --user 0 $p | Out-Null }
    if (@(Get-Pacotes -d) -contains $p) { Write-Host "  [FALHOU] $p" } else { Write-Host "  [REATIVADO] $p" }
}

Write-Host '== 2/4 Apps do backup que não estão instalados'
$agora = @(Get-Pacotes)
$sumidos = @(Get-PacotesDoBackup | Where-Object { $agora -notcontains $_ })
if ($sumidos.Count -eq 0) { Write-Host '  nenhum' }
foreach ($p in $sumidos) {
    $r = Invoke-TvShell cmd package install-existing $p
    if ($r -match 'installed') { Write-Host "  [REINSTALADO] $p" }
    else { Write-Host "  [NÃO DÁ PARA RESTAURAR AQUI] $p - reinstale pela Play Store" }
}

Write-Host '== 3/4 App Para você'
if ($remover) {
    if (Test-AppInstalado) {
        Invoke-AdbTv uninstall $PacoteApp | Out-Null
        Write-Host "  [DESINSTALADO] $PacoteApp"
    } else { Write-Host '  já não estava instalado' }
} else { Write-Host '  mantido (use --remover-app para desinstalar)' }

Write-Host '== 4/4 Launcher padrão'
$atual = Get-LauncherAtivo
if ($atual -eq $originalComp) {
    Write-Host "  [OK] Home -> $atual"
} else {
    # Ex.: alguém escolheu "Sempre" para o Para você num diálogo. Fixa o original como padrão.
    Invoke-TvShell cmd package set-home-activity --user 0 $originalComp | Out-Null
    $atual = Get-LauncherAtivo
    if ($atual -eq $originalComp) { Write-Host "  [OK] Home -> $atual (definido como padrão)" }
    else { Write-Host "  [ATENÇÃO] Home -> $atual; esperado $originalComp. Tente com --remover-app." }
}
Invoke-TvShell input keyevent KEYCODE_HOME | Out-Null

Write-Host ''
Compare-ComBackup | Out-Null
