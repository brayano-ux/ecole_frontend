# Tests d'intégration

Ces scripts démarrent l'application et la testent comme un utilisateur, par son API HTTP.
Ils ne touchent jamais la vraie base de l'école : ils utilisent des bases jetables (H2, dans `sortie/`)
ou la base de **test** MySQL `gestion_ecole_test`.

À lancer avant chaque nouvelle version.

## Lancer

Dans PowerShell, depuis ce dossier :

```powershell
$env:JAVA_HOME = 'C:\Users\PC\.jdks\temurin-21.0.12.1'
.\lancer-tests.ps1 -Construire
```

Pour inclure les tests sur la base de test MySQL (MySQL démarré, base `gestion_ecole_test` déjà remplie) :

```powershell
$env:TEST_ADMIN_MDP = '<mot de passe du compte admin de la base de TEST>'
.\lancer-tests.ps1 -AvecMySQL
```

Le bilan s'affiche à la fin. Le script renvoie le code 1 si un test échoue.

## Contenu

| Script | Serveur | Ce qui est vérifié |
|---|---|---|
| `test_bureau.py` | bureau, H2 jetable (8082) | première configuration, comptes, sauvegardes, import et restauration |
| `test_multipostes.py` | ses propres serveurs (18090-18099) | serveur partagé, recherche par les postes, reprise de la base « un poste », configuration réservée au PC serveur, limite des connexions, déblocage du compte administrateur, arrêt propre |
| `test_matieres.py` | base de test MySQL (8081) | matières et coefficients par classe |
| `test_enseignant.py` | base de test MySQL | comptes enseignants et droits de saisie |
| `test_bulletins.py` | base de test MySQL | bulletins séquence, trimestre, annuel |
| `test_style.py` | base de test MySQL | mise en page des bulletins, établissement |
| `test_photo_tech.py` | base de test MySQL | photos des élèves, modèle de bulletin technique (Pillow requis : `pip install pillow`) |
| `test_groupes_photo.py` | base de test MySQL | groupe de matière obligatoire (7 groupes) sur les deux modèles de bulletin, photo de l'élève dans les PDF (un par un et en lot) |
| `test_non_compose.py` | base de test MySQL | matière non composée : « / », 0 point, coefficient compté ; bandeau « Rappel des moyennes » sur les deux modèles |

Les tests MySQL s'appuient sur les données déjà présentes dans la base de test (classes, élèves, enseignants).

Les fichiers produits (PDF, bases jetables, journaux des serveurs) vont dans `sortie/`, qui n'est pas enregistré dans git.
