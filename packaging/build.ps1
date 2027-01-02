param(
  [string]$NodePath = 'C:\Program Files\nodejs\node.exe',
  [string]$Version,
  [string]$OutputDirectory,
  [string]$SdkPackage,
  [string]$SourceCommit
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
if (!$Version) { $Version = (Get-Content -LiteralPath (Join-Path $root 'VERSION') -Raw).Trim() }
if ($Version -cnotmatch '^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)(?:-(?:alpha|beta|rc|preview)(?:\.[0-9]+)?)?$') { throw 'Version must be X.Y.Z, optionally followed by -alpha, -beta, -rc or -preview and a number.' }
$numericVersion = ($Version -split '-')[0]
if (($numericVersion -split '\.' | Where-Object { [long]$_ -gt 65534 })) { throw 'Version exceeds Windows assembly limits.' }
$releaseName = "SimpleBacklog-$Version-win-x64"
$dist = if ($OutputDirectory) { [IO.Path]::GetFullPath($OutputDirectory) } else { Join-Path $root 'dist' }
$release = Join-Path $dist $releaseName
$zip = Join-Path $dist ($releaseName + '.zip')
$runtimeHash = '3331E1FFE19874215472217C5E94F5A0C6D8E18C4AC7111D3937AA0AD5E9B4A5'
$licenseHash = '4573185D56580DA2B890BA34A85A409257640F1C5632EADE4300137266194D18'
$license = Join-Path $PSScriptRoot 'licenses\NODE-LICENSE.txt'
if (!$SdkPackage) { $SdkPackage = Join-Path $root 'microsoft.web.webview2.1.0.2903.40.nupkg' }
$sdkHash = 'EF128016DD1E51C59178C827ED5B8AA3322C57AFA8675D930F8109505542AD74'
if ((Get-FileHash -LiteralPath $sdkPackage -Algorithm SHA256).Hash -ne $sdkHash) { throw 'Unexpected WebView2 SDK package checksum.' }
$csc = Join-Path $env:WINDIR 'Microsoft.NET\Framework64\v4.0.30319\csc.exe'
if ((Get-FileHash -LiteralPath $NodePath -Algorithm SHA256).Hash -ne $runtimeHash) { throw 'Expected official Windows x64 Node.js v24.15.0 runtime.' }
if ((Get-FileHash -LiteralPath $license -Algorithm SHA256).Hash -ne $licenseHash) { throw 'Unexpected Node.js license checksum.' }
if ((Test-Path -LiteralPath $release) -or (Test-Path -LiteralPath $zip)) { throw 'Release already exists. Use a fresh version or move the prior build.' }
New-Item -ItemType Directory -Path $release -Force | Out-Null
foreach($sub in 'app\assets','backend','runtime','licenses') { New-Item -ItemType Directory -Path (Join-Path $release $sub) -Force | Out-Null }
[IO.File]::WriteAllText((Join-Path $release 'VERSION'), $Version + "`n", [Text.UTF8Encoding]::new($false))
$files = @('app\index.html','app\app.js','app\storage.js','app\shortcuts.js','app\style.css','app\assets\covers.png','app\assets\app-icon.png','backend\backup.cjs','backend\onedrive.cjs','backend\sync.cjs','backend\backup-credentials.cjs','backend\credentials.cjs','backend\demo-catalog.json','backend\dialogs.cjs','backend\igdb.cjs','backend\launch.cjs','backend\self-test.cjs','backend\session.cjs','backend\server.cjs','backend\store.cjs')
foreach($relative in $files) { Copy-Item -LiteralPath (Join-Path $root $relative) -Destination (Join-Path $release $relative) }
Copy-Item -LiteralPath $NodePath -Destination (Join-Path $release 'runtime\node.exe')
Copy-Item -LiteralPath $license -Destination (Join-Path $release 'licenses\NODE-LICENSE.txt')
Add-Type -AssemblyName System.IO.Compression.FileSystem
$sdk = [IO.Compression.ZipFile]::OpenRead($sdkPackage)
try {
  $sdkFiles = @{
    'lib/net462/Microsoft.Web.WebView2.Core.dll' = 'Microsoft.Web.WebView2.Core.dll'
    'lib/net462/Microsoft.Web.WebView2.WinForms.dll' = 'Microsoft.Web.WebView2.WinForms.dll'
    'runtimes/win-x64/native/WebView2Loader.dll' = 'WebView2Loader.dll'
    'LICENSE.txt' = 'licenses\WEBVIEW2-LICENSE.txt'
    'NOTICE.txt' = 'licenses\WEBVIEW2-NOTICE.txt'
  }
  foreach ($entry in $sdkFiles.Keys) {
    $item = $sdk.GetEntry($entry)
    if (!$item) { throw "SDK file missing: $entry" }
    [IO.Compression.ZipFileExtensions]::ExtractToFile($item, (Join-Path $release $sdkFiles[$entry]))
  }
} finally { $sdk.Dispose() }
foreach ($document in 'LICENSE','NOTICE.md') {
  Copy-Item -LiteralPath (Join-Path $root $document) -Destination (Join-Path $release $document)
}
$sourceUrl = 'https://github.com/Canettieri/simple-backlog'
if ($SourceCommit) {
  if ($SourceCommit -cnotmatch '^[a-f0-9]{40}$') { throw 'SourceCommit must be a full Git commit SHA.' }
  $sourceUrl = "https://github.com/Canettieri/simple-backlog/archive/$SourceCommit.zip"
}
$readme = (Get-Content -LiteralPath (Join-Path $PSScriptRoot 'LEIA-ME.txt') -Raw -Encoding UTF8).Replace('@VERSION@', $Version).Replace('@SOURCE_URL@', $sourceUrl)
[IO.File]::WriteAllText((Join-Path $release 'LEIA-ME.txt'), $readme, [Text.UTF8Encoding]::new($false))
$exe = Join-Path $release 'Simple Backlog.exe'
$icon = Join-Path $PSScriptRoot 'SimpleBacklog.ico'
$source = Join-Path $PSScriptRoot 'Launcher.cs'
$assemblyInfo = Join-Path ([IO.Path]::GetTempPath()) ("SimpleBacklog-" + [guid]::NewGuid() + ".cs")
try {
  [IO.File]::WriteAllText($assemblyInfo, @"
using System.Reflection;
[assembly: AssemblyVersion("$numericVersion.0")]
[assembly: AssemblyFileVersion("$numericVersion.0")]
[assembly: AssemblyInformationalVersion("$Version")]
"@, [Text.UTF8Encoding]::new($true))
  & $csc /nologo /codepage:65001 /target:winexe /platform:x64 /optimize+ /reference:System.Windows.Forms.dll /reference:System.Drawing.dll "/reference:$release\Microsoft.Web.WebView2.Core.dll" "/reference:$release\Microsoft.Web.WebView2.WinForms.dll" "/win32icon:$icon" "/out:$exe" $source $assemblyInfo
  if ($LASTEXITCODE -ne 0) { throw 'Launcher compilation failed.' }
} finally {
  if (Test-Path -LiteralPath $assemblyInfo) { Remove-Item -LiteralPath $assemblyInfo }
}
$testExe = Join-Path $release 'webview2-runtime-tests.exe'
try {
  & $csc /nologo /codepage:65001 /target:exe /platform:x64 /main:WebView2RuntimeTests /reference:System.Windows.Forms.dll /reference:System.Drawing.dll "/reference:$release\Microsoft.Web.WebView2.Core.dll" "/reference:$release\Microsoft.Web.WebView2.WinForms.dll" "/out:$testExe" $source (Join-Path $root 'tests\webview2-runtime.test.cs')
  if ($LASTEXITCODE -ne 0) { throw 'WebView2 dependency tests compilation failed.' }
  & $testExe
  if ($LASTEXITCODE -ne 0) { throw 'WebView2 dependency tests failed.' }
} finally {
  if (Test-Path -LiteralPath $testExe) { Remove-Item -LiteralPath $testExe }
}
[IO.File]::WriteAllText((Join-Path $release 'Abrir ambiente de teste.cmd'),"@echo off`r`nstart `"`" `"%~dp0Simple Backlog.exe`" --demo`r`n",[Text.Encoding]::ASCII)
$test=Start-Process -FilePath $exe -ArgumentList '--self-test' -WindowStyle Hidden -Wait -PassThru
if($test.ExitCode -ne 0){throw "Portable self-test failed: $($test.ExitCode)"}
Write-Host 'Portable executable self-test: OK'
$manifest=Get-ChildItem -LiteralPath $release -Recurse -File | Sort-Object FullName | ForEach-Object { (Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash.ToLowerInvariant()+'  '+$_.FullName.Substring($release.Length+1).Replace('\','/') }
[IO.File]::WriteAllLines((Join-Path $release 'SHA256SUMS.txt'),[string[]]$manifest,[Text.UTF8Encoding]::new($false))
Compress-Archive -LiteralPath $release -DestinationPath $zip -CompressionLevel Optimal
$hash=(Get-FileHash -LiteralPath $zip -Algorithm SHA256).Hash.ToLowerInvariant()
[IO.File]::WriteAllText($zip+'.sha256',$hash+'  '+[IO.Path]::GetFileName($zip)+[Environment]::NewLine,[Text.Encoding]::ASCII)
Write-Host "Portable folder: $release"
Write-Host "ZIP: $zip"
