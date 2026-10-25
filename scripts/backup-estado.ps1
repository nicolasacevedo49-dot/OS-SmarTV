# Tira um retrato (somente leitura) do estado da TV.
# - Primeira execução: cria backups\original\ (feito UMA vez, nunca sobrescrito).
# - Execuções seguintes: cria backups\snapshots\AAAA-MM-DD-HHMM\.
# Nenhum comando aqui altera a TV: só listagens, leituras e "adb pull".
. "$PSScriptRoot\lib\comum.ps1"
if (-not (Connect-Tv)) { exit 1 }

if (Test-Path $BackupOriginal) {
    $dest = Join-Path $Raiz ("backups\snapshots\" + (Get-Date -Format 'yyyy-MM-dd-HHmm'))
    $tipo = 'Snapshot'
    if (Test-Path $dest) { Write-Host "Já existe um snapshot neste minuto: $dest"; exit 1 }
    Write-Host "backups\original\ já existe - não será refeito. Criando snapshot em $dest"
} else {
    $dest = $BackupOriginal
    $tipo = 'Backup ORIGINAL'
    Write-Host "Criando backup original em $dest"
}
New-Item -ItemType Directory -Force $dest | Out-Null

$descricoes = New-Object System.Collections.Generic.List[string]
function Save-Captura([string]$arquivo, [string]$descricao, [bool]$ordenar, [string[]]$comando) {
    $saida = @(Invoke-TvShell @comando)   # @(): saída vazia vira lista vazia (arquivo vazio), não nulo
    if ($ordenar) { $saida = @($saida | Sort-Object) }
    [System.IO.File]::WriteAllLines((Join-Path $dest $arquivo), [string[]]$saida, (New-Object System.Text.UTF8Encoding $false))
    $descricoes.Add("$arquivo|$descricao$(if ($ordenar) { ' (ordenado)' })|``$($comando -join ' ')``")
    Write-Host "  ok  $arquivo"
}

Save-Captura 'packages-all.txt' 'Todos os pacotes, com caminho do APK' $true @('pm', 'list', 'packages', '-f')
Save-Captura 'packages-disabled.txt' 'Pacotes desativados' $true @('pm', 'list', 'packages', '-d')
Save-Captura 'packages-enabled.txt' 'Pacotes ativos' $true @('pm', 'list', 'packages', '-e')
Save-Captura 'packages-3rdparty.txt' 'Pacotes de terceiros' $true @('pm', 'list', 'packages', '-3')
Save-Captura 'packages-system.txt' 'Pacotes de sistema' $true @('pm', 'list', 'packages', '-s')
Save-Captura 'packages-with-uninstalled.txt' 'Pacotes incluindo os removidos para o usuário 0' $true @('pm', 'list', 'packages', '-u')
Save-Captura 'home-resolve-activity.txt' 'Launcher padrão (quem responde ao HOME); última linha = componente' $false @('cmd', 'package', 'resolve-activity', '--brief', '-a', 'android.intent.action.MAIN', '-c', 'android.intent.category.HOME')
Save-Captura 'home-candidates.txt' 'Todas as atividades candidatas a HOME' $false @('cmd', 'package', 'query-activities', '--brief', '-a', 'android.intent.action.MAIN', '-c', 'android.intent.category.HOME')
Save-Captura 'preferred.txt' 'Atividades preferidas (vazio = nenhuma)' $false @('dumpsys', 'package', 'preferred')
Save-Captura 'preferred-xml.txt' 'Atividades preferidas em XML' $false @('dumpsys', 'package', 'preferred-xml')
Save-Captura 'settings-global.txt' 'Configurações globais' $false @('settings', 'list', 'global')
Save-Captura 'settings-secure.txt' 'Configurações seguras' $false @('settings', 'list', 'secure')
Save-Captura 'settings-system.txt' 'Configurações de sistema' $false @('settings', 'list', 'system')
Save-Captura 'getprop.txt' 'Todas as propriedades do sistema' $false @('getprop')
Save-Captura 'users.txt' 'Usuários do Android' $false @('pm', 'list', 'users')
Save-Captura 'wm-size.txt' 'Resolução da tela' $false @('wm', 'size')
Save-Captura 'wm-density.txt' 'Densidade da tela' $false @('wm', 'density')
Save-Captura 'meminfo.txt' 'Memória (/proc/meminfo)' $false @('cat', '/proc/meminfo')

$launcher = ((Get-Content (Join-Path $dest 'home-resolve-activity.txt') | Select-Object -Last 1).Trim()).Split('/')[0]
Save-Captura 'launcher-dumpsys.txt' "dumpsys do pacote do launcher original ($launcher)" $false @('dumpsys', 'package', $launcher)

# Cópia do APK do launcher (versão instalada + cópia de fábrica em /system, se legível).
$pastaApk = Join-Path $dest 'launcher-apk'
New-Item -ItemType Directory -Force $pastaApk | Out-Null
$notas = New-Object System.Collections.Generic.List[string]
foreach ($linha in (Invoke-TvShell pm path $launcher)) {
    if ($linha -notlike 'package:*') { continue }
    $caminho = $linha -replace '^package:', ''
    $saida = Invoke-AdbTv pull $caminho (Join-Path $pastaApk (Split-Path $caminho -Leaf))
    if ($saida -match 'pulled') { Write-Host "  ok  launcher-apk\$(Split-Path $caminho -Leaf)" } else { $notas.Add("- Falha ao copiar $caminho") }
}
$fabrica = (Get-Content (Join-Path $dest 'launcher-dumpsys.txt') | Where-Object { $_ -match 'codePath=/system' } | Select-Object -First 1) -replace '.*codePath=', ''
if ($fabrica) {
    $saida = Invoke-AdbTv pull $fabrica.Trim() (Join-Path $pastaApk 'fabrica')
    if ($saida -match 'pulled') { Write-Host '  ok  launcher-apk\fabrica' } else { $notas.Add("- Falha ao copiar a versão de fábrica em $fabrica") }
}

# MANIFEST.md com descrição e sha256 de cada arquivo.
$getprop = Get-Content (Join-Path $dest 'getprop.txt')
$modelo = ($getprop | Where-Object { $_ -like '*[ro.product.model]*' }) -replace '.*: \[(.*)\]', '$1'
$versaoAndroid = ($getprop | Where-Object { $_ -like '*[ro.build.version.release]*' }) -replace '.*: \[(.*)\]', '$1'
$m = New-Object System.Collections.Generic.List[string]
$m.Add("# $tipo do estado da TV"); $m.Add('')
$m.Add("Data: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss zzz')")
$m.Add("TV: $Tv - modelo $modelo, Android $versaoAndroid")
$m.Add("Launcher padrão no momento do backup: ``$((Get-Content (Join-Path $dest 'home-resolve-activity.txt') | Select-Object -Last 1).Trim())``"); $m.Add('')
$m.Add('Estes arquivos são somente leitura e NUNCA devem ser editados ou sobrescritos.')
$m.Add('São a referência usada por `scripts/restaurar-original` para desfazer alterações.'); $m.Add('')
$m.Add('## Arquivos'); $m.Add(''); $m.Add('| Arquivo | Descrição | Comando na TV |'); $m.Add('|---|---|---|')
foreach ($d in $descricoes) { $p = $d.Split('|'); $m.Add("| ``$($p[0])`` | $($p[1]) | $($p[2]) |") }
$m.Add("| ``launcher-apk/`` | APK(s) do launcher original ($launcher): instalado + cópia de fábrica | ``pm path`` + ``adb pull`` |"); $m.Add('')
if ($notas.Count -gt 0) { $m.Add('## Observações'); $m.Add(''); $notas | ForEach-Object { $m.Add($_) }; $m.Add('') }
$m.Add('## Checksums (sha256)'); $m.Add(''); $m.Add('```')
Get-ChildItem $dest -Recurse -File | Sort-Object FullName | ForEach-Object {
    $rel = $_.FullName.Substring($dest.Length + 1).Replace('\', '/')
    $m.Add("$((Get-FileHash $_.FullName -Algorithm SHA256).Hash.ToLower()) *$rel")
}
$m.Add('```')
[System.IO.File]::WriteAllLines((Join-Path $dest 'MANIFEST.md'), [string[]]$m, (New-Object System.Text.UTF8Encoding $false))
Write-Host '  ok  MANIFEST.md'

# Somente leitura.
Get-ChildItem $dest -Recurse -File | ForEach-Object { $_.IsReadOnly = $true }
Write-Host "Pronto: $dest"
