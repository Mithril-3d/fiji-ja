param(
    [string]$FijiDir = "C:\Program Files\Fiji",
    [switch]$Deploy
)

$ErrorActionPreference = "Stop"

$jdkBin = (Get-ChildItem "$FijiDir\java" -Recurse -Filter "javac.exe" | Select-Object -First 1).Directory.FullName
if (-not $jdkBin) {
    throw "Fiji bundled JDK (javac.exe) not found under $FijiDir\java"
}
$javac = Join-Path $jdkBin "javac.exe"
$jarExe = Join-Path $jdkBin "jar.exe"

$projectRoot = $PSScriptRoot
$buildDir = Join-Path $projectRoot "build"
$outJar = Join-Path $buildDir "imagej-ja.jar"

# Compile in TEMP to avoid Windows Controlled Folder Access blocking javac.exe writes into Documents
$tmpBuild = Join-Path $env:TEMP "imagej-ja-build"
$classesDir = Join-Path $tmpBuild "classes"
$tmpJar = Join-Path $tmpBuild "imagej-ja.jar"

try {
    if (Test-Path $tmpBuild) {
        Remove-Item $tmpBuild -Recurse -Force
    }
    New-Item -ItemType Directory -Path $classesDir -Force | Out-Null

    $cp = (Get-ChildItem "$FijiDir\jars" -Filter "*.jar" | ForEach-Object { $_.FullName }) -join ";"
    $sources = Get-ChildItem "$projectRoot\src\main\java" -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }

    Write-Host "[1/3] Compiling $($sources.Count) Java sources with Fiji JDK..."
    & $javac -encoding UTF-8 --release 11 -proc:none -cp $cp -d $classesDir $sources
    if ($LASTEXITCODE -ne 0) {
        throw "javac failed with exit code $LASTEXITCODE"
    }

    Write-Host "[2/3] Copying resources..."
    Copy-Item "$projectRoot\src\main\resources\*" $classesDir -Recurse -Force

    Write-Host "[3/3] Packaging imagej-ja.jar..."
    & $jarExe cf $tmpJar -C $classesDir .
    if ($LASTEXITCODE -ne 0) {
        throw "jar packaging failed with exit code $LASTEXITCODE"
    }

    New-Item -ItemType Directory -Path $buildDir -Force | Out-Null
    Copy-Item $tmpJar $outJar -Force
    Write-Host "Built successfully: $outJar"

    if ($Deploy) {
        $pluginsDir = Join-Path $FijiDir "plugins"
        $destJar = Join-Path $pluginsDir "imagej-ja.jar"
        Copy-Item $outJar $destJar -Force
        Write-Host "Deployed to: $destJar"
    }
} finally {
    if (Test-Path $tmpBuild) {
        Remove-Item $tmpBuild -Recurse -Force -ErrorAction SilentlyContinue
    }
}
