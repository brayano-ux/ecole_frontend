; Installateur d'École Numérique, version « un poste » (une base sur ce PC, aucun serveur).
; Même identifiant que les versions 1.x : met à jour une version « un poste » déjà installée
; sans toucher aux données (%LOCALAPPDATA%\EcoleNumerique).
; Compilé par creer-installateur.ps1 -PosteUnique, qui fournit Version, Source (application jpackage) et Icone.

#ifndef Version
  #define Version "2.2.0"
#endif

[Setup]
AppId={{7C1F4E2A-9B3D-4C5E-8A21-5E0B6D3F9A47}
AppName=École Numérique
AppVersion={#Version}
AppPublisher=École Numérique
AppVerName=École Numérique {#Version} (un poste)
; Installation pour l'utilisateur courant sans droits administrateur ; un administrateur peut choisir « tous les utilisateurs »
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
DefaultDirName={autopf}\EcoleNumerique
DefaultGroupName=École Numérique
DisableProgramGroupPage=yes
OutputBaseFilename=EcoleNumerique-PosteUnique-Setup-{#Version}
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
Source: "debloquer-admin.ps1"; DestDir: "{app}\outils"; Flags: ignoreversion

[Icons]
Name: "{group}\École Numérique"; Filename: "{app}\EcoleNumerique.exe"
Name: "{group}\Débloquer le compte administrateur"; Filename: "powershell.exe"; Parameters: "-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File ""{app}\outils\debloquer-admin.ps1"" -PosteUnique"; IconFilename: "{app}\EcoleNumerique.exe"; Comment: "Mot de passe administrateur oublié : donne un mot de passe provisoire"
Name: "{group}\Désinstaller École Numérique"; Filename: "{uninstallexe}"
Name: "{autodesktop}\École Numérique"; Filename: "{app}\EcoleNumerique.exe"; Tasks: bureau

[Run]
Filename: "{app}\EcoleNumerique.exe"; Description: "Lancer École Numérique"; Flags: nowait postinstall skipifsilent

[Messages]
FinishedLabel=École Numérique est installé.%n%nVos données (base, sauvegardes) sont enregistrées dans %LOCALAPPDATA%\EcoleNumerique et sont conservées en cas de désinstallation ou de mise à jour.

[Code]
const
  CLE = 'Software\Microsoft\Windows\CurrentVersion\Uninstall\{7C1F4E2A-9B3D-4C5E-8A21-5E0B6D3F9A47}_is1';

{ La version multi-postes (installée pour tout le PC, avec un serveur) occupe le même dossier et la même icône :
  on propose de la retirer d'abord. Ses données (C:\ProgramData\EcoleNumerique) restent sur le PC. }
function InitializeSetup(): Boolean;
var
  Desinstalleur, Type_: String;
  Code: Integer;
begin
  Result := True;
  if RegQueryStringValue(HKLM64, CLE, 'Inno Setup: Setup Type', Type_) and
     ((Type_ = 'serveur') or (Type_ = 'poste')) then
  begin
    if MsgBox('La version multi-postes d''École Numérique est installée sur ce PC.' + #13#10#13#10 +
              'Pour installer la version « un poste », elle doit d''abord être désinstallée ' +
              '(Windows demandera les droits administrateur).' + #13#10#13#10 +
              'Si ce PC servait déjà de serveur à d''autres postes, faites d''abord une sauvegarde ' +
              'depuis l''application (page Sauvegardes) pour la réimporter ensuite.' + #13#10#13#10 +
              'Désinstaller la version multi-postes maintenant ?', mbConfirmation, MB_YESNO) <> IDYES then
    begin
      Result := False;
      Exit;
    end;
    if RegQueryStringValue(HKLM64, CLE, 'UninstallString', Desinstalleur) then
    begin
      if not ShellExec('runas', RemoveQuotes(Desinstalleur), '/SILENT /SUPPRESSMSGBOXES /NORESTART', '',
                       SW_SHOW, ewWaitUntilTerminated, Code) then
      begin
        MsgBox('La désinstallation de la version multi-postes n''a pas pu être lancée.', mbError, MB_OK);
        Result := False;
      end;
    end;
  end;
end;
