# =====================================================================
# Ecole Numerique - reglages Windows du serveur de l'ecole (multi-postes).
# Lance par l'installateur (droits administrateur) :
#   -Action installer   : protege le dossier des donnees, ouvre le pare-feu
#                         au reseau local, cree la tache de demarrage, demarre
#   -Action arreter     : arret propre du serveur (mise a jour)
#   -Action desinstaller: arret, suppression de la tache et des regles pare-feu
# Les donnees (%ProgramData%\EcoleNumerique) ne sont jamais supprimees.
# Fichier volontairement en ASCII (lu par Windows PowerShell 5.1).
# =====================================================================
param(
    [Parameter(Mandatory = $true)][ValidateSet('installer', 'arreter', 'desinstaller')][string]$Action,
    [string]$App = ''
)
$ErrorActionPreference = 'Stop'

$Tache = 'EcoleNumeriqueServeur'
$Processus = 'EcoleNumeriqueServeur'
$Groupe = 'EcoleNumerique'
$Donnees = Join-Path $env:ProgramData 'EcoleNumerique'
$Journal = Join-Path $Donnees 'journaux\installation.log'

function Ecrire($texte) {
    try {
        New-Item -ItemType Directory -Force (Split-Path $Journal) | Out-Null
        Add-Content -Path $Journal -Value ("{0:yyyy-MM-dd HH:mm:ss}  {1}" -f (Get-Date), $texte) -Encoding UTF8
    } catch { }
    Write-Host $texte
}

function Port {
    $fichier = Join-Path $Donnees 'parametres.properties'
    if (Test-Path $fichier) {
        foreach ($ligne in Get-Content $fichier) {
            if ($ligne -match '^\s*port\s*=\s*(\d{2,5})\s*$') { return [int]$Matches[1] }
        }
    }
    return 18080
}

function Arreter {
    if (-not (Get-Process -Name $Processus -ErrorAction SilentlyContinue)) { return }
    Ecrire 'Arret du serveur...'
    New-Item -ItemType File -Force (Join-Path $Donnees 'arreter') | Out-Null
    try { Wait-Process -Name $Processus -Timeout 60 -ErrorAction Stop } catch { }
    if (Get-Process -Name $Processus -ErrorAction SilentlyContinue) {
        Ecrire 'Le serveur ne repond pas : arret force.'
        try { Stop-ScheduledTask -TaskName $Tache -ErrorAction SilentlyContinue } catch { }
        Get-Process -Name $Processus -ErrorAction SilentlyContinue | Stop-Process -Force
        Start-Sleep -Seconds 2
    }
    Remove-Item -Force (Join-Path $Donnees 'arreter') -ErrorAction SilentlyContinue
}

try {
switch ($Action) {
    'arreter' { Arreter }

    'desinstaller' {
        Arreter
        Unregister-ScheduledTask -TaskName $Tache -Confirm:$false -ErrorAction SilentlyContinue
        Remove-NetFirewallRule -Group $Groupe -ErrorAction SilentlyContinue
        Ecrire 'Serveur desinstalle (les donnees sont conservees).'
    }

    'installer' {
        if (-not $App -or -not (Test-Path (Join-Path $App "$Processus.exe"))) { throw "Programme du serveur introuvable dans '$App'." }
        $port = Port

        # Dossier des donnees : reserve au systeme et aux administrateurs (base, cle de session)
        New-Item -ItemType Directory -Force $Donnees | Out-Null
        & icacls.exe $Donnees /inheritance:r /grant:r '*S-1-5-18:(OI)(CI)F' '*S-1-5-32-544:(OI)(CI)F' | Out-Null
        if ($LASTEXITCODE -ne 0) { throw 'Impossible de proteger le dossier des donnees.' }

        # Pare-feu : seulement les PC du reseau local
        Remove-NetFirewallRule -Group $Groupe -ErrorAction SilentlyContinue
        New-NetFirewallRule -DisplayName 'Ecole Numerique - serveur (TCP)' -Group $Groupe -Direction Inbound `
            -Protocol TCP -LocalPort $port -RemoteAddress LocalSubnet -Action Allow -Profile Any | Out-Null
        New-NetFirewallRule -DisplayName 'Ecole Numerique - recherche du serveur (UDP)' -Group $Groupe -Direction Inbound `
            -Protocol UDP -LocalPort ($port + 1) -RemoteAddress LocalSubnet -Action Allow -Profile Any | Out-Null

        # Demarrage avec Windows, sans session ouverte, sans limite de duree, meme sur batterie
        # (pas de variable $action : PowerShell confond avec le parametre $Action)
        $commande = New-ScheduledTaskAction -Execute (Join-Path $App "$Processus.exe") -WorkingDirectory $App
        $declencheur = New-ScheduledTaskTrigger -AtStartup
        $compte = New-ScheduledTaskPrincipal -UserId 'SYSTEM' -LogonType ServiceAccount -RunLevel Highest
        $reglages = New-ScheduledTaskSettingsSet -ExecutionTimeLimit ([TimeSpan]::Zero) -AllowStartIfOnBatteries `
            -DontStopIfGoingOnBatteries -StartWhenAvailable -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 1) `
            -MultipleInstances IgnoreNew
        Register-ScheduledTask -TaskName $Tache -Action $commande -Trigger $declencheur -Principal $compte `
            -Settings $reglages -Description 'Serveur Ecole Numerique (donnees partagees par les postes)' -Force | Out-Null

        Start-ScheduledTask -TaskName $Tache
        Ecrire "Serveur installe (port $port) et demarre."
    }
}
} catch {
    Ecrire "ERREUR ($Action) : $($_.Exception.Message)"
    exit 1
}
