# =====================================================================
# École Numérique — débloquer le compte administrateur (secours).
# À lancer sur le PC serveur (raccourci du menu Démarrer, droits administrateur Windows).
# Le serveur donne un mot de passe provisoire au compte administrateur et ce script l'affiche.
#   -Email   : compte administrateur visé (sinon : demandé ; vide = le compte de la première configuration)
#   -Donnees : dossier des données (essais) ; par défaut %ProgramData%\EcoleNumerique
#   -SansFenetre : pas de fenêtres, résultat écrit dans la console (essais)
# =====================================================================
param(
    [string]$Email = $null,
    [string]$Donnees = '',
    [switch]$SansFenetre
)
$ErrorActionPreference = 'Stop'
$Titre = 'École Numérique'
$Processus = 'EcoleNumeriqueServeur'
$Tache = 'EcoleNumeriqueServeur'
$parDefaut = -not $Donnees
if ($parDefaut) { $Donnees = Join-Path $env:ProgramData 'EcoleNumerique' }

if (-not $SansFenetre) {
    Add-Type -AssemblyName System.Windows.Forms
    Add-Type -AssemblyName Microsoft.VisualBasic
}

function Dire([string]$texte, [string]$icone = 'Information') {
    if ($SansFenetre) { Write-Output $texte; return }
    [void][System.Windows.Forms.MessageBox]::Show($texte, $Titre, 'OK', $icone)
}

# Droits administrateur Windows : nécessaires pour écrire dans le dossier des données du serveur
$estAdmin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole(
    [Security.Principal.WindowsBuiltInRole]::Administrator)
if ($parDefaut -and -not $estAdmin) {
    try {
        Start-Process -FilePath 'powershell.exe' -Verb RunAs -WindowStyle Hidden -ArgumentList @(
            '-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', "`"$PSCommandPath`"")
    } catch {
        Dire "Il faut accepter la demande des droits administrateur de Windows pour débloquer le compte." 'Warning'
    }
    exit
}

if (-not (Test-Path (Join-Path $Donnees 'base'))) {
    Dire "Ce PC n'est pas le serveur de l'école (aucune base dans $Donnees).`n`nLancez ce raccourci sur le PC serveur." 'Warning'
    exit 1
}

if ($null -eq $Email) {
    $Email = [Microsoft.VisualBasic.Interaction]::InputBox(
        "Email du compte administrateur à débloquer.`n`nLaissez vide pour le compte créé lors de la première configuration.",
        $Titre, '')
    $cible = if ($Email.Trim()) { "le compte « $($Email.Trim()) »" } else { "le compte administrateur principal" }
    $ok = [System.Windows.Forms.MessageBox]::Show(
        "Un nouveau mot de passe provisoire va être donné à $cible.`nL'ancien mot de passe ne marchera plus.`n`nContinuer ?",
        $Titre, 'YesNo', 'Question')
    if ($ok -ne 'Yes') { exit }
}

$demande = Join-Path $Donnees 'reinitialiser-admin'
$resultat = Join-Path $Donnees 'securite\reinitialisation-admin.txt'
Remove-Item -Force $resultat -ErrorAction SilentlyContinue
[IO.File]::WriteAllText($demande, $Email.Trim(), (New-Object Text.UTF8Encoding($false)))

# Le serveur traite la demande (il la prendra au démarrage s'il est arrêté)
if ($parDefaut -and -not (Get-Process -Name $Processus -ErrorAction SilentlyContinue)) {
    try { Start-ScheduledTask -TaskName $Tache } catch { }
}
$fin = (Get-Date).AddSeconds(150)
while (-not (Test-Path $resultat) -and (Get-Date) -lt $fin) { Start-Sleep -Milliseconds 500 }
if (-not (Test-Path $resultat)) {
    Remove-Item -Force $demande -ErrorAction SilentlyContinue
    Dire "Le serveur ne répond pas. Vérifiez qu'il est démarré (redémarrez le PC serveur), puis réessayez." 'Error'
    exit 1
}

$valeurs = @{}
foreach ($ligne in [IO.File]::ReadAllLines($resultat, [Text.Encoding]::UTF8)) {
    $i = $ligne.IndexOf('=')
    if ($i -gt 0) { $valeurs[$ligne.Substring(0, $i)] = $ligne.Substring($i + 1) }
}
Remove-Item -Force $resultat -ErrorAction SilentlyContinue

if ($valeurs.ContainsKey('erreur')) {
    Dire $valeurs['erreur'] 'Warning'
    exit 1
}
Dire ("Compte débloqué.`n`n" +
      "Email : $($valeurs['email'])`n" +
      "Mot de passe provisoire : $($valeurs['motDePasse'])`n`n" +
      "Notez-le, connectez-vous, puis changez-le tout de suite dans « Mon profil ».")
