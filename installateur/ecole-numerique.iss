; Installateur d'École Numérique, version multi-postes.
; Un seul installateur, deux choix :
;   - Serveur : ce PC garde la base de l'école et démarre le serveur avec Windows ;
;   - Poste   : ce PC ouvre l'application du serveur de l'école (aucune donnée sur le poste).
; Compilé par creer-installateur.ps1, qui fournit Version, Source (application jpackage) et Icone.

#ifndef Version
  #define Version "2.0.0"
#endif

[Setup]
AppId={{7C1F4E2A-9B3D-4C5E-8A21-5E0B6D3F9A47}
AppName=École Numérique
AppVersion={#Version}
AppPublisher=École Numérique
AppVerName=École Numérique {#Version}
; Pour tous les utilisateurs du PC (pare-feu, démarrage du serveur avec Windows)
PrivilegesRequired=admin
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
CloseApplications=yes
RestartApplications=no
UsePreviousSetupType=yes

[Languages]
Name: "fr"; MessagesFile: "compiler:Languages\French.isl"

[Types]
Name: "serveur"; Description: "Serveur de l'école : ce PC garde les données (un seul PC par école)"
Name: "poste"; Description: "Poste : ce PC se connecte au serveur de l'école"

[Components]
Name: "programme"; Description: "École Numérique"; Types: serveur poste; Flags: fixed
Name: "serveur"; Description: "Serveur de l'école (base de données, démarrage avec Windows)"; Types: serveur

[Tasks]
Name: "bureau"; Description: "Créer une icône sur le Bureau"; GroupDescription: "Raccourcis :"

[Files]
Source: "{#Source}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "serveur-windows.ps1"; DestDir: "{app}\outils"; Flags: ignoreversion
Source: "debloquer-admin.ps1"; DestDir: "{app}\outils"; Flags: ignoreversion; Components: serveur
; copie utilisée avant l'installation pour arrêter proprement un serveur déjà installé
Source: "serveur-windows.ps1"; Flags: dontcopy

[Icons]
Name: "{group}\École Numérique"; Filename: "{app}\EcoleNumerique.exe"
Name: "{group}\Débloquer le compte administrateur"; Filename: "powershell.exe"; Parameters: "-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File ""{app}\outils\debloquer-admin.ps1"""; IconFilename: "{app}\EcoleNumerique.exe"; Comment: "Mot de passe administrateur oublié : donne un mot de passe provisoire"; Components: serveur
Name: "{group}\Désinstaller École Numérique"; Filename: "{uninstallexe}"
Name: "{autodesktop}\École Numérique"; Filename: "{app}\EcoleNumerique.exe"; Tasks: bureau

[Run]
Filename: "{app}\EcoleNumerique.exe"; Description: "Lancer École Numérique"; Flags: nowait postinstall skipifsilent runasoriginaluser

[UninstallRun]
Filename: "powershell.exe"; Parameters: "-NoProfile -ExecutionPolicy Bypass -File ""{app}\outils\serveur-windows.ps1"" -Action desinstaller"; Flags: runhidden waituntilterminated; RunOnceId: "DesinstallerServeur"

[Messages]
FinishedLabel=École Numérique est installé.%n%nSur le PC serveur, les données sont dans %PROGRAMDATA%\EcoleNumerique et sont conservées en cas de mise à jour ou de désinstallation.%n%nSur les autres PC de l'école, installez ce même programme en choisissant « Poste ».

[Code]
const
  CLE_ANCIENNE = 'Software\Microsoft\Windows\CurrentVersion\Uninstall\{7C1F4E2A-9B3D-4C5E-8A21-5E0B6D3F9A47}_is1';

function DossierServeur(): String;
begin
  Result := ExpandConstant('{commonappdata}\EcoleNumerique');
end;

function DossierAncien(): String;
begin
  Result := ExpandConstant('{localappdata}\EcoleNumerique');
end;

{ Avant de copier les fichiers : arrêter un serveur déjà installé, retirer la version « un poste ». }
function PrepareToInstall(var NeedsRestart: Boolean): String;
var
  Code: Integer;
  Desinstalleur: String;
begin
  Result := '';
  { La version « un poste » est encore ouverte : sa base doit être fermée pour être reprise }
  if FileExists(DossierAncien() + '\adresse.txt') then
  begin
    Result := 'L''ancienne version d''École Numérique est encore ouverte.' + #13#10 +
              'Fermez-la (icône près de l''horloge → Quitter), puis relancez l''installation.';
    Exit;
  end;

  ExtractTemporaryFile('serveur-windows.ps1');
  Exec('powershell.exe', '-NoProfile -ExecutionPolicy Bypass -File "' + ExpandConstant('{tmp}\serveur-windows.ps1') + '" -Action arreter',
       '', SW_HIDE, ewWaitUntilTerminated, Code);

  { Version « un poste » installée pour l'utilisateur : on la retire (ses données restent sur le PC) }
  if RegQueryStringValue(HKCU, CLE_ANCIENNE, 'UninstallString', Desinstalleur) then
  begin
    Exec(RemoveQuotes(Desinstalleur), '/VERYSILENT /SUPPRESSMSGBOXES /NORESTART', '', SW_HIDE, ewWaitUntilTerminated, Code);
  end;
end;

{ Serveur sans base : on lui signale la base de la version « un poste » de ce PC, qu'il reprendra au démarrage. }
procedure CurStepChanged(CurStep: TSetupStep);
var
  Lignes: TArrayOfString;
  Code: Integer;
begin
  { Mise en route du serveur (dossier protégé, pare-feu, démarrage avec Windows) : un échec est signalé }
  if (CurStep = ssPostInstall) and WizardIsComponentSelected('serveur') then
  begin
    WizardForm.StatusLabel.Caption := 'Réglage du serveur de l''école (pare-feu, démarrage avec Windows)...';
    if not Exec('powershell.exe', '-NoProfile -ExecutionPolicy Bypass -File "' + ExpandConstant('{app}\outils\serveur-windows.ps1') +
                '" -Action installer -App "' + ExpandConstant('{app}') + '"', '', SW_HIDE, ewWaitUntilTerminated, Code) or (Code <> 0) then
      MsgBox('La mise en route du serveur de l''école a échoué : les postes ne pourront pas s''y connecter.' + #13#10#13#10 +
             'Détails : ' + ExpandConstant('{commonappdata}') + '\EcoleNumerique\journaux\installation.log' + #13#10#13#10 +
             'Relancez l''installation ; si le problème continue, contactez votre fournisseur.', mbError, MB_OK);
  end;

  if (CurStep = ssInstall) and WizardIsComponentSelected('serveur') then
  begin
    if FileExists(DossierAncien() + '\base\ecole.mv.db') and not FileExists(DossierServeur() + '\base\ecole.mv.db') then
    begin
      ForceDirectories(DossierServeur());
      SetArrayLength(Lignes, 1);
      Lignes[0] := DossierAncien();
      SaveStringsToUTF8File(DossierServeur() + '\ancienne-base.txt', Lignes, False);
    end;
  end;
end;
