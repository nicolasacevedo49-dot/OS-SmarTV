# Torna o "Para você" o launcher da TV DESATIVANDO (não removendo) o launcher original.
# Totalmente reversível com: .\scripts\restaurar-original.ps1
#
# Só age se: (1) backups\original\ existe e está completo; (2) o app está instalado;
# (3) o app abre de verdade (sem travar) agora. Pede confirmação, a não ser com --sim.
# Uso: .\scripts\ativar-launcher.ps1 [--sim]
. "$PSScriptRoot\lib\comum.ps1"
$confirmado = ($args -contains '--sim') -or ($args -contains '-Sim')

Write-Host '== 1/4 Backup do estado original'
foreach ($f in 'MANIFEST.md', 'home-resolve-activity.txt', 'packages-all.txt', 'packages-disabled.txt') {
    if (-not (Test-Path (Join-Path $BackupOriginal $f))) {
        Write-Host "ERRO: falta backups\original\$f. Sem backup completo não é seguro continuar."
        Write-Host '      Rode .\scripts\backup-estado.ps1 com a TV no estado original.'
        exit 1
    }
}
$original = Get-LauncherOriginalPacote
if (-not $original -or $original -eq $PacoteApp -or $original -eq 'android') {
    Write-Host "ERRO: launcher original no backup inválido ('$original')."; exit 1
}
Write-Host "[OK]  Backup presente. Launcher original: $original"

Write-Host '== 2/4 Conexão e app instalado'
if (-not (Connect-Tv)) { exit 1 }
if (-not (Test-AppInstalado)) { Write-Host 'ERRO: o app não está instalado. Rode: .\scripts\instalar-versao.ps1 <versão>'; exit 1 }
$atual = Get-LauncherAtivo
if ($atual.Split('/')[0] -eq $PacoteApp) { Write-Host 'O Para você já é o launcher. Nada a fazer.'; exit 0 }
Write-Host "[OK]  App instalado. Launcher ativo agora: $atual"

Write-Host '== 3/4 Teste: o app abre?'
$saida = Invoke-TvShell am start -W -n $AtividadeApp
if (-not ($saida -match 'Status: ok')) { Write-Host 'ERRO: o app não abriu:'; $saida | ForEach-Object { Write-Host $_ }; exit 1 }
Start-Sleep -Seconds 6
$processo = Invoke-TvShell pidof $PacoteApp
$topo = Invoke-TvShell dumpsys activity activities | Where-Object { $_ -match 'mResumedActivity' } | Select-Object -First 1
if (-not $processo -or -not ($topo -match [regex]::Escape($PacoteApp))) {
    Write-Host 'ERRO: o app abriu mas não continuou na tela (travou ou fechou). Não vou ativar.'; exit 1
}
Write-Host "[OK]  App abriu e continua rodando (pid $processo)"

Write-Host '== 4/4 Ativar'
Write-Host "Isto vai DESATIVAR (não apagar) o launcher original '$original'."
Write-Host 'Para desfazer a qualquer momento: .\scripts\restaurar-original.ps1'
Write-Host 'Leia antes docs\EMERGENCIA.md (o que fazer se a TV ficar em tela preta).'
if (-not $confirmado) {
    $resposta = Read-Host 'Digite SIM para continuar'
    if ($resposta -cne 'SIM') { Write-Host 'Cancelado. Nada foi alterado.'; exit 1 }
}
Invoke-TvShell pm disable-user --user 0 $original | ForEach-Object { Write-Host $_ }
Start-Sleep -Seconds 2
$novo = Get-LauncherAtivo
Write-Host "Launcher ativo agora: $novo"
if ($novo.Split('/')[0] -eq $PacoteApp) {
    Invoke-TvShell input keyevent KEYCODE_HOME | Out-Null
    Write-Host '[OK]  Pronto! Aperte Home no controle para confirmar.'
} elseif ($novo -match 'ResolverActivity') {
    Write-Host "[ATENÇÃO] O Android vai perguntar qual tela inicial usar: escolha 'Para você' e depois 'Sempre'."
    Invoke-TvShell input keyevent KEYCODE_HOME | Out-Null
} else {
    Write-Host "[ATENÇÃO] O Home não foi para o Para você ($novo). Desfazendo por segurança..."
    Invoke-TvShell pm default-state --user 0 $original | Out-Null
    Write-Host 'Launcher original reativado. Nada mais foi alterado.'
    exit 1
}
