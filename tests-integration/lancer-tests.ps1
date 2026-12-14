# =====================================================================
# École Numérique — tests d'intégration (voir LISEZMOI.md).
#   .\lancer-tests.ps1               : tests sans MySQL (mode bureau + multi-postes)
#   .\lancer-tests.ps1 -AvecMySQL    : ajoute les tests sur la base de TEST MySQL (gestion_ecole_test)
#   -Construire                      : reconstruit d'abord l'application (pages + serveur)
# Renvoie le code 1 si un test échoue.
# =====================================================================
param(
    [switch]$AvecMySQL,
    [switch]$Construire
)
# 'Continue' : les avertissements des outils (sortie d'erreur) ne doivent pas arrêter le lanceur
$ErrorActionPreference = 'Continue'
$ici = $PSScriptRoot
$projet = Split-Path $ici
$racine = Split-Path $projet
$sortie = Join-Path $ici 'sortie'
New-Item -ItemType Directory -Force $sortie | Out-Null
$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { 'java' }
$jar = Join-Path $projet 'target\gestion-0.0.1-SNAPSHOT.jar'
$web = Join-Path $racine 'frontend\dist\frontend\browser'

if ($Construire) {
    Push-Location (Join-Path $racine 'frontend'); cmd /c "npx ng build"; $c = $LASTEXITCODE; Pop-Location
    if ($c -ne 0) { throw 'Construction des pages en échec.' }
    Push-Location $projet; cmd /c "`"$(Join-Path $projet mvnw.cmd)`" -q -o -DskipTests package"; $c = $LASTEXITCODE; Pop-Location
    if ($c -ne 0) { throw 'Construction du serveur en échec.' }
}
if (-not (Test-Path $jar)) { throw "Application introuvable ($jar) : relancez avec -Construire." }

$resultats = [ordered]@{}

function Attendre([string]$url) {
    for ($i = 0; $i -lt 90; $i++) {
        try { Invoke-WebRequest -UseBasicParsing -TimeoutSec 3 $url | Out-Null; return } catch { Start-Sleep 2 }
    }
    throw "Le serveur de test ne démarre pas ($url)."
}

function Lancer([string]$script) {
    Write-Host "`n=== $script" -ForegroundColor Cyan
    & python (Join-Path $ici $script)
    $resultats[$script] = ($LASTEXITCODE -eq 0)
}

function Demarrer([string[]]$arguments, [string]$journal) {
    Start-Process -FilePath $java -ArgumentList $arguments -PassThru -WindowStyle Hidden `
        -RedirectStandardOutput (Join-Path $sortie "$journal.out") -RedirectStandardError (Join-Path $sortie "$journal.err")
}

# ---------------------------------------------------------------- mode bureau (base H2 jetable)
$donnees = Join-Path $sortie 'bureau'
if (Test-Path $donnees) { Remove-Item -Recurse -Force $donnees }
$cle = -join ((48..57) + (65..90) + (97..122) | Get-Random -Count 48 | ForEach-Object { [char]$_ })
$p = Demarrer @("-Dapp.donnees=$donnees", "-Dapp.jwt.secret=$cle", "-Dapp.frontend.dir=$web", '-jar', $jar,
                '--spring.profiles.active=bureau', '--server.port=8082') 'serveur-bureau'
try {
    Attendre 'http://127.0.0.1:8082/api/installation'
    Lancer 'test_bureau.py'
} finally { Stop-Process -Id $p.Id -Force -ErrorAction SilentlyContinue }

# ---------------------------------------------------------------- multi-postes (démarre ses propres serveurs)
Lancer 'test_multipostes.py'

# ---------------------------------------------------------------- base de TEST MySQL
if ($AvecMySQL) {
    if (-not $env:TEST_ADMIN_MDP) { throw 'Indiquez le mot de passe du compte admin de la base de TEST : $env:TEST_ADMIN_MDP = "..."' }
    $env:SERVER_PORT = '8081'
    $env:DB_URL = 'jdbc:mysql://localhost:3306/gestion_ecole_test'
    $env:FRONTEND_DIR = $web
    $env:BACKUP_ENABLED = 'false'
    $p = Demarrer @('-jar', $jar) 'serveur-mysql'
    try {
        Attendre 'http://localhost:8081/api/installation'
        foreach ($t in 'test_matieres.py', 'test_enseignant.py', 'test_bulletins.py', 'test_style.py', 'test_photo_tech.py', 'test_groupes_photo.py', 'test_non_compose.py') { Lancer $t }
    } finally { Stop-Process -Id $p.Id -Force -ErrorAction SilentlyContinue }
}

Write-Host "`n=== Bilan" -ForegroundColor Cyan
$echecs = 0
foreach ($k in $resultats.Keys) {
    if ($resultats[$k]) { Write-Host "  OK     $k" -ForegroundColor Green } else { Write-Host "  ÉCHEC  $k" -ForegroundColor Red; $echecs++ }
}
if ($echecs) { exit 1 }
