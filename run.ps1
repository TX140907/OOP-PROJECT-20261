param(
    [switch]$BuildOnly
)

$ErrorActionPreference = 'Stop'
$projectRoot = $PSScriptRoot
Set-Location -LiteralPath $projectRoot

$localJdkBin = Join-Path $projectRoot "oracleJdk-27\bin"
if (Test-Path (Join-Path $localJdkBin "javac.exe")) {
    $env:JAVA_HOME = Join-Path $projectRoot "oracleJdk-27"
    $env:PATH = "$localJdkBin;$env:PATH"
}

$outputDir = Join-Path $projectRoot "build\classes"
if (-not (Test-Path $outputDir)) {
    New-Item -ItemType Directory -Force -Path $outputDir | Out-Null
}

$nativeSource = Join-Path $projectRoot "src\main\cpp\SanbakaVideoConverter.cpp"
$nativeDir = Join-Path $projectRoot "build\native"
if (Test-Path $nativeSource) {
    $nativeCompiler = Get-Command g++ -ErrorAction SilentlyContinue
    if ($null -eq $nativeCompiler) {
        Write-Warning "g++ not found; the game will use its Java video conversion fallback."
    } else {
        New-Item -ItemType Directory -Force -Path $nativeDir | Out-Null
        $nativeLibrary = Join-Path $nativeDir "SanbakaVideoConverter.dll"
        & $nativeCompiler.Source -std=c++17 -O3 -shared -static -static-libgcc -static-libstdc++ `
            -o $nativeLibrary $nativeSource
        if ($LASTEXITCODE -ne 0) {
            Write-Warning "C++ video converter build failed; the game will use its Java fallback."
        }
    }
}

Get-ChildItem -Path "$projectRoot\src\main\java" -Recurse -Filter "tempCodeRunnerFile*.java" | Remove-Item -Force -ErrorAction SilentlyContinue
$sourceFiles = @(Get-ChildItem -Path "$projectRoot\src\main\java" -Recurse -Filter "*.java" | ForEach-Object FullName)

if ($sourceFiles.Count -eq 0) {
    Write-Error "No java source files found in src/main/java"
    exit 1
}

Write-Host "Compiling $($sourceFiles.Count) Java files..." -ForegroundColor Yellow
& javac -encoding UTF-8 -d $outputDir $sourceFiles
if ($LASTEXITCODE -ne 0) {
    Write-Error "Build failed!"
    exit $LASTEXITCODE
}
Write-Host "Build succeeded!" -ForegroundColor Green

if ($BuildOnly) {
    exit 0
}

Write-Host "Launching Sanbaka Game..." -ForegroundColor Cyan
$cp = "$outputDir;$(Join-Path $projectRoot 'assets');$projectRoot"
$javaArgs = @(
    '--enable-native-access=ALL-UNNAMED',
    '-Dsun.awt.noerasebackground=true',
    '-Dsun.java2d.d3d=false',
    '-Dsun.java2d.opengl=true',
    '-Dsanbaka.perfLog=false',
    '-cp', $cp,
    'sanbaka.SanbakaGame'
)

& java @javaArgs
exit $LASTEXITCODE
