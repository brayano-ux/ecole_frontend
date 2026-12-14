# =====================================================================
# Fabrique la version installable d'École Numérique (multi-postes :
# un PC serveur garde la base, les autres postes s'y connectent).
#   -PosteUnique : version « un poste » (une base sur ce PC, sans serveur),
#                  installateur EcoleNumerique-PosteUnique-Setup-<version>.exe
#   1. compile les pages (Angular) et le serveur (Spring Boot)
#   2. crée l'application autonome avec Java intégré (jpackage)
#   3. emballe le tout en EcoleNumerique-Setup-<version>.exe (Inno Setup 6)
# Usage (PowerShell, depuis n'importe où) :
#   powershell -ExecutionPolicy Bypass -File gestion\installateur\creer-installateur.ps1 [-Version 1.0.0]
# Résultat : gestion\installateur\sortie\
# =====================================================================
param(
    [string]$Version = "2.2.0",
    [switch]$PosteUnique
)
$ErrorActionPreference = "Stop"

$ici       = $PSScriptRoot
$gestion   = Split-Path $ici -Parent
$frontend  = Join-Path (Split-Path $gestion -Parent) "frontend"
$travail   = Join-Path $ici "travail"
$sortie    = Join-Path $ici "sortie"

function Etape($texte) { Write-Host ""; Write-Host "==> $texte" -ForegroundColor Cyan }

# --- Java 21 (avec jpackage) ---
$jdk = $env:JAVA_HOME
if (-not $jdk -or -not (Test-Path (Join-Path $jdk "bin\jpackage.exe"))) {
    $jdk = Get-ChildItem (Join-Path $env:USERPROFILE ".jdks") -Directory -ErrorAction SilentlyContinue |
           Where-Object { Test-Path (Join-Path $_.FullName "bin\jpackage.exe") } |
           Sort-Object Name -Descending | Select-Object -First 1 -ExpandProperty FullName
}
if (-not $jdk) { throw "JDK 21 introuvable : définissez JAVA_HOME (le dossier doit contenir bin\jpackage.exe)." }
$env:JAVA_HOME = $jdk
Write-Host "JDK : $jdk"

Etape "Compilation des pages (Angular)"
& cmd /c "cd /d `"$frontend`" && npx ng build"
if ($LASTEXITCODE -ne 0) { throw "Échec de la compilation des pages." }
$pages = Join-Path $frontend "dist\frontend\browser"
if (-not (Test-Path (Join-Path $pages "index.html"))) { throw "Pages compilées introuvables : $pages" }

Etape "Compilation du serveur (Spring Boot)"
& cmd /c "cd /d `"$gestion`" && .\mvnw.cmd -q -DskipTests package"
if ($LASTEXITCODE -ne 0) { throw "Échec de la compilation du serveur." }
$jar = Join-Path $gestion "target\gestion-0.0.1-SNAPSHOT.jar"

Etape "Préparation des fichiers"
if (Test-Path $travail) { Remove-Item -Recurse -Force $travail }
$entree = Join-Path $travail "entree"
New-Item -ItemType Directory -Force $entree, (Join-Path $travail "web"), $sortie | Out-Null
Copy-Item $jar (Join-Path $entree "EcoleNumerique.jar")
Copy-Item -Recurse (Join-Path $pages "*") (Join-Path $travail "web")
$icone = Join-Path $travail "EcoleNumerique.ico"
& (Join-Path $jdk "bin\java.exe") -cp (Join-Path $gestion "target\classes") (Join-Path $ici "CreerIcone.java") $icone
if ($LASTEXITCODE -ne 0) { throw "Échec de la création de l'icône." }

Etape "Application autonome avec Java intégré (jpackage)"
# Second programme : le serveur de l'école, démarré par Windows (sans fenêtre)
$serveurProps = Join-Path $travail "EcoleNumeriqueServeur.properties"
@"
arguments=--serveur
java-options=-Dapp.frontend.dir=`$APPDIR/../web -Xmx1024m -Dfile.encoding=UTF-8
win-console=false
"@ | Set-Content -Path $serveurProps -Encoding ASCII
# Version « un poste » : l'icône lance l'application avec sa base (--bureau), sans serveur
$lancement = if ($PosteUnique) { @('--arguments', '--bureau') }
             else { @('--arguments', '--poste', '--add-launcher', "EcoleNumeriqueServeur=$serveurProps") }
$image = Join-Path $travail "image"
$modules = "java.base,java.desktop,java.sql,java.naming,java.management,java.instrument,java.logging,java.xml," +
           "java.prefs,java.scripting,java.security.jgss,java.net.http,java.compiler,java.transaction.xa,java.rmi," +
           "jdk.unsupported,jdk.crypto.ec,jdk.zipfs,jdk.localedata,jdk.charsets,jdk.management"
& (Join-Path $jdk "bin\jpackage.exe") `
    --type app-image `
    --name "EcoleNumerique" `
    --app-version $Version `
    --vendor "École Numérique" `
    --description "Gestion scolaire : élèves, notes, bulletins, paiements" `
    --icon $icone `
    --input $entree `
    --main-jar "EcoleNumerique.jar" `
    @lancement `
    --java-options '-Dapp.frontend.dir=$APPDIR\..\web' `
    --java-options "-Xmx768m" `
    --java-options "-Dfile.encoding=UTF-8" `
    --app-content (Join-Path $travail "web") `
    --add-modules $modules `
    --jlink-options "--strip-debug --no-header-files --no-man-pages" `
    --dest $image
if ($LASTEXITCODE -ne 0) { throw "Échec de jpackage." }
$appli = Join-Path $image "EcoleNumerique"
Write-Host "Application autonome : $appli"

Etape "Installateur (Inno Setup)"
$iscc = @(
    "${env:ProgramFiles(x86)}\Inno Setup 6\ISCC.exe",
    "$env:ProgramFiles\Inno Setup 6\ISCC.exe",
    "$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe"
) | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $iscc) {
    Write-Host "Inno Setup 6 n'est pas installé : l'installateur .exe n'a pas été créé." -ForegroundColor Yellow
    Write-Host "Installez-le (gratuit) : winget install JRSoftware.InnoSetup  puis relancez ce script."
    Write-Host "En attendant, l'application autonome est utilisable telle quelle : $appli\EcoleNumerique.exe"
    exit 0
}
& $iscc "/DVersion=$Version" "/DSource=$appli" "/DIcone=$icone" "/O$sortie" (Join-Path $ici $(if ($PosteUnique) { "ecole-numerique-poste-unique.iss" } else { "ecole-numerique.iss" }))
if ($LASTEXITCODE -ne 0) { throw "Échec d'Inno Setup." }

Etape "Terminé"
Get-ChildItem $sortie -Filter "*.exe" | ForEach-Object { Write-Host ("{0}  ({1:N0} Mo)" -f $_.FullName, ($_.Length / 1MB)) -ForegroundColor Green }
