param(
    [string]$FijiDir = "C:\Program Files\Fiji",
    [switch]$Restore
)

$ErrorActionPreference = "Stop"

$javaLib = (Get-ChildItem "$FijiDir\java" -Recurse -Filter "fontconfig.properties.src" | Select-Object -First 1).Directory.FullName
if (-not $javaLib) {
    throw "Fiji bundled JDK lib directory (fontconfig.properties.src) not found under $FijiDir\java"
}

$srcFile = Join-Path $javaLib "fontconfig.properties.src"
$propFile = Join-Path $javaLib "fontconfig.properties"
$bfcFile = Join-Path $javaLib "fontconfig.bfc"
$bfcBak = Join-Path $javaLib "fontconfig.bfc.bak"

if ($Restore) {
    if (Test-Path $propFile) { Remove-Item $propFile -Force }
    if (Test-Path $bfcBak) { Move-Item $bfcBak $bfcFile -Force }
    Write-Host "Restored original Fiji JDK fontconfig."
    exit 0
}

# Backup original binary fontconfig so Java loads our text fontconfig.properties
if ((Test-Path $bfcFile) -and (-not (Test-Path $bfcBak))) {
    Move-Item $bfcFile $bfcBak -Force
    Write-Host "Backed up: $bfcBak"
} elseif (Test-Path $bfcFile) {
    Remove-Item $bfcFile -Force
}

$content = Get-Content $srcFile -Raw -Encoding ASCII

# Replace MS Gothic with Meiryo UI for crisp ClearType anti-aliased Japanese menus & dialogs
$content = $content -replace "sansserif\.plain\.japanese=MS Gothic", "sansserif.plain.japanese=Meiryo UI"
$content = $content -replace "sansserif\.bold\.japanese=MS Gothic", "sansserif.bold.japanese=Meiryo UI Bold"
$content = $content -replace "sansserif\.italic\.japanese=MS Gothic", "sansserif.italic.japanese=Meiryo UI"
$content = $content -replace "sansserif\.bolditalic\.japanese=MS Gothic", "sansserif.bolditalic.japanese=Meiryo UI Bold"

$content = $content -replace "dialog\.plain\.japanese=MS Gothic", "dialog.plain.japanese=Meiryo UI"
$content = $content -replace "dialog\.bold\.japanese=MS Gothic", "dialog.bold.japanese=Meiryo UI Bold"
$content = $content -replace "dialog\.italic\.japanese=MS Gothic", "dialog.italic.japanese=Meiryo UI"
$content = $content -replace "dialog\.bolditalic\.japanese=MS Gothic", "dialog.bolditalic.japanese=Meiryo UI Bold"

$content = $content -replace "dialoginput\.plain\.japanese=MS Gothic", "dialoginput.plain.japanese=Meiryo UI"
$content = $content -replace "dialoginput\.bold\.japanese=MS Gothic", "dialoginput.bold.japanese=Meiryo UI Bold"
$content = $content -replace "dialoginput\.italic\.japanese=MS Gothic", "dialoginput.italic.japanese=Meiryo UI"
$content = $content -replace "dialoginput\.bolditalic\.japanese=MS Gothic", "dialoginput.bolditalic.japanese=Meiryo UI Bold"

if ($content -notmatch "filename\.Meiryo_UI=") {
    $content += "`r`nfilename.Meiryo_UI=MEIRYO.TTC`r`nfilename.Meiryo_UI_Bold=MEIRYOB.TTC`r`n"
}

[IO.File]::WriteAllText($propFile, $content, (New-Object System.Text.ASCIIEncoding))
Write-Host "Installed ClearType Japanese fontconfig (Meiryo UI): $propFile"
