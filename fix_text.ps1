$ErrorActionPreference = 'Stop'
$root = 'D:\Storage\Pixdroid\app\src\main\java\com\pixdroid\app'
$q = [string][char]0xFFFD
$utf8 = New-Object System.Text.UTF8Encoding($false)

function Fix($rel, $pairs) {
    $p = Join-Path $root $rel
    $t = [System.IO.File]::ReadAllText($p, [System.Text.Encoding]::UTF8)
    foreach ($pair in $pairs) {
        $t = $t.Replace($pair[0], $pair[1])
    }
    [System.IO.File]::WriteAllText($p, $t, $utf8)
}

# README
$rp = 'D:\Storage\Pixdroid\README.md'
$rt = [System.IO.File]::ReadAllText($rp, [System.Text.Encoding]::UTF8)
$rt = $rt.Replace(" $q ", ' - ').Replace("0.5${q}4", '0.5-4')
[System.IO.File]::WriteAllText($rp, $rt, $utf8)

Fix 'ui\screens\settings\MiscSettings.kt' @(
    @("only $q never", 'only - never'),
    @("plus(`"$q`")", 'plus("...")'),
    @("?: `"$q`"", '?: "..."')
)
Fix 'ui\screens\CreateShared.kt' @(
    @("edit $q light, mood, colour, texture$q", 'edit - light, mood, colour, texture...')
)
Fix 'ui\screens\CreateSingleScreen.kt' @(
    @("direction $q e.g.", 'direction - e.g.'),
    @(" $q ", ' - ')
)
Fix 'ui\screens\CreateBatchScreen.kt' @(
    @(" $q ", ' - '),
    @("Calculating$q", 'Calculating...'),
    @("?: `"$q`"", '?: "-"')
)
Fix 'ui\screens\CreateHubScreen.kt' @(@(" $q ", ' - '))
Fix 'ui\screens\CollectionsScreen.kt' @(
    @("Packing images$q", 'Packing images...'),
    @(" $q ", ' - ')
)
Fix 'ui\screens\PresetsScreen.kt' @(@(" $q ", ' - '))
Fix 'ui\screens\ViewerScreen.kt' @(@(" $q ", ' - '))
Fix 'ui\AppViewModel.kt' @(@(" $q ", ' - '))
Fix 'engine\queue\NotificationHelper.kt' @(@(" $q ", ' - '))
Fix 'ui\common\Format.kt' @(
    @(" $q ", ' - '),
    @("+ `"$q`"", '+ "..."')
)
Fix 'ui\screens\settings\SettingsHomeScreen.kt' @(@(" $q ", ' - '))
Fix 'engine\generation\BatchPlanner.kt' @(@("+ `"$q`"", '+ "..."'))
Fix 'engine\enhancement\LocalUpscaler.kt' @(
    @('${targetW}' + $q + '${targetH}', '${targetW}x${targetH}'),
    @("Local upscale $q", 'Local upscale x'),
    @("Requested $q" + '$requestedFactor', 'Requested x$requestedFactor'),
    @("3${q}3", '3x3')
)
Fix 'core\security\SecureStore.kt' @(
    @("return `"$q`"", 'return "*"'),
    @("return `"$q$q$q`"", 'return "***"'),
    @('+ "' + $q + $q + $q + '" +', '+ "***" +')
)
Fix 'ui\screens\settings\SettingsSecurity.kt' @(
    @("Testing$q", 'Testing...'),
    @("Text(`"$q ", 'Text("* ')
)

Write-Output 'done'
