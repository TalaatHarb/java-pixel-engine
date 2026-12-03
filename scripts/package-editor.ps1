<#
.SYNOPSIS
Packages the editor as a portable Windows app image that can build games without
any other installation: it bundles a JDK runtime (with jpackage and jmods),
Maven, the engine artifacts and the sample project.

.DESCRIPTION
Run after `mvn install` from the repository root. Produces
target\editor-package\dist\PixelEditor-<version>-windows.zip.
#>
param(
	[string]$Version = '0.0.1',
	[string]$JdkHome = $env:JAVA_HOME,
	[string]$MavenHome = $env:MAVEN_HOME,
	[string]$Repository = (Join-Path $HOME '.m2\repository')
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent

# jpackage on Windows needs a numeric version with up to three parts.
$appVersion = ($Version -replace '^v', '') -replace '[^0-9.].*$', ''
if ($appVersion -notmatch '^\d+(\.\d+){0,2}$') { throw "Invalid version '$Version'" }

if (-not $JdkHome) { $JdkHome = Split-Path (Split-Path (Get-Command java).Source) }
if (-not (Test-Path "$JdkHome\bin\jpackage.exe")) { throw "No jpackage in $JdkHome; use a JDK 17 or newer." }
if (-not (Test-Path "$JdkHome\jmods")) { throw "$JdkHome has no jmods folder, which the editor needs to build games." }
if (-not $MavenHome) { $MavenHome = Split-Path (Split-Path (Get-Command mvn).Source) }
if (-not (Test-Path "$MavenHome\bin\mvn.cmd")) { throw "Maven not found in $MavenHome" }

$jar = Get-ChildItem "$root\game-engine-editor\target" -Filter 'game-engine-editor-*-jar-with-dependencies.jar' |
	Select-Object -First 1
if (-not $jar) { throw 'Build the project first (mvn install).' }
$engineVersion = $jar.Name -replace '^game-engine-editor-(.+)-jar-with-dependencies\.jar$', '$1'

$work = Join-Path $root 'target\editor-package'
if (Test-Path $work) { Remove-Item -Recurse -Force $work }
$inputDir = New-Item -ItemType Directory "$work\input"
$content = New-Item -ItemType Directory "$work\content"
Copy-Item $jar.FullName "$inputDir\pixel-editor.jar"

Write-Host "Bundling Maven from $MavenHome"
Copy-Item -Recurse $MavenHome "$content\maven"

Write-Host "Bundling engine $engineVersion from $Repository"
foreach ($artifact in 'java-pixel-engine', 'game-engine', 'game-engine-swing', 'game-engine-groovy') {
	$source = Join-Path $Repository "net\talaatharb\$artifact\$engineVersion"
	if (-not (Test-Path $source)) { throw "$source is missing; run mvn install first." }
	$target = "$content\repository\net\talaatharb\$artifact"
	New-Item -ItemType Directory -Force $target | Out-Null
	Copy-Item -Recurse $source $target
}

Copy-Item -Recurse "$root\game-engine-editor\sample-project" "$content\sample-project"
Remove-Item -Recurse -Force "$content\sample-project\build" -ErrorAction SilentlyContinue

Write-Host "Creating the runtime from $JdkHome"
$modules = (& "$JdkHome\bin\java.exe" --list-modules) -replace '@.*', '' | Where-Object { $_ -notmatch 'incubator' }
& "$JdkHome\bin\jlink.exe" --module-path "$JdkHome\jmods" --add-modules ($modules -join ',') `
	--strip-debug --no-man-pages --no-header-files --output "$work\runtime"
if ($LASTEXITCODE -ne 0) { throw 'jlink failed' }

Write-Host 'Running jpackage'
& "$JdkHome\bin\jpackage.exe" --type app-image --name PixelEditor --dest "$work\image" `
	--input $inputDir --main-jar pixel-editor.jar --main-class net.talaatharb.gameengine.editor.EditorApp `
	--runtime-image "$work\runtime" --app-version $appVersion --vendor 'java-pixel-engine' `
	--description 'Pixel Editor for java-pixel-engine games' `
	--app-content "$content\maven,$content\repository,$content\sample-project" `
	--java-options '--enable-native-access=ALL-UNNAMED' `
	--java-options '-Dpixel.maven.home=$APPDIR\..\maven' `
	--java-options '-Dpixel.engine.repo=$APPDIR\..\repository' `
	--java-options '-Dpixel.sample.project=$APPDIR\..\sample-project'
if ($LASTEXITCODE -ne 0) { throw 'jpackage failed' }
# The editor runs jpackage (and so jlink) to build games, which needs the jmods;
# jpackage leaves them out of the runtime it copies.
Copy-Item -Recurse "$JdkHome\jmods" "$work\image\PixelEditor\runtime\jmods"

$dist = New-Item -ItemType Directory "$work\dist"
$zip = Join-Path $dist "PixelEditor-$appVersion-windows.zip"
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::CreateFromDirectory("$work\image\PixelEditor", $zip,
	[IO.Compression.CompressionLevel]::Optimal, $true)
Write-Host "Created $zip ($([math]::Round((Get-Item $zip).Length / 1MB)) MB)"
if ($env:GITHUB_OUTPUT) { "zip=$zip" | Out-File -Append -Encoding utf8 $env:GITHUB_OUTPUT }
