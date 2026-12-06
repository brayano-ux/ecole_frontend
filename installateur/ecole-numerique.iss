; Installateur d'École Numérique (version installable : un poste, une base).
; Compilé par creer-installateur.ps1, qui fournit Version, Source (application jpackage) et Icone.

#ifndef Version
  #define Version "1.0.0"
#endif

[Setup]
AppId={{7C1F4E2A-9B3D-4C5E-8A21-5E0B6D3F9A47}
AppName=École Numérique
AppVersion={#Version}
AppPublisher=École Numérique
AppVerName=École Numérique {#Version}
; Installation pour l'utilisateur courant sans droits administrateur ; un administrateur peut choisir « tous les utilisateurs »
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
DefaultDirName={autopf}\EcoleNumerique
DefaultGroupName=École Numérique
DisableProgramGroupPage=yes
OutputBaseFilename=EcoleNumerique-Setup-{#Version}
SetupIconFile={#Icone}
UninstallDisplayIcon={app}\EcoleNumerique.exe
Compression=lzma2/max
SolidCompression=yes
WizardStyle=modern
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
MinVersion=10.0
; Ferme l'application si elle tourne pendant une mise à jour ou une désinstallation
CloseApplications=yes
RestartApplications=no

[Languages]
Name: "fr"; MessagesFile: "compiler:Languages\French.isl"

[Tasks]
Name: "bureau"; Description: "Créer une icône sur le Bureau"; GroupDescription: "Raccourcis :"

[Files]
Source: "{#Source}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\École Numérique"; Filename: "{app}\EcoleNumerique.exe"
Name: "{group}\Désinstaller École Numérique"; Filename: "{uninstallexe}"
Name: "{autodesktop}\École Numérique"; Filename: "{app}\EcoleNumerique.exe"; Tasks: bureau

[Run]
Filename: "{app}\EcoleNumerique.exe"; Description: "Lancer École Numérique"; Flags: nowait postinstall skipifsilent

[Messages]
FinishedLabel=École Numérique est installé.%n%nVos données (base, sauvegardes) sont enregistrées dans %LOCALAPPDATA%\EcoleNumerique et sont conservées en cas de désinstallation ou de mise à jour.
