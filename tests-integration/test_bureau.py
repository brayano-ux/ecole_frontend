import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from commun import SORTIE, ADMIN_EMAIL, ADMIN_MDP, URL_MYSQL, URL_BUREAU, JAVA, JAR, WEB, PROJET
import json, urllib.request, urllib.error, urllib.parse, sys, time, gzip, io

BASE = URL_BUREAU
DOSSIER = SORTIE + os.sep
ok = ko = 0

def call(method, path, body=None, token=None, brut=False, octets=None):
    data = octets if octets is not None else (json.dumps(body).encode() if body is not None else None)
    req = urllib.request.Request(BASE + path, method=method, data=data)
    req.add_header('Content-Type', 'application/octet-stream' if octets is not None else 'application/json')
    if token:
        req.add_header('Authorization', 'Bearer ' + token)
    try:
        with urllib.request.urlopen(req, timeout=120) as r:
            t = r.read()
            if brut:
                return r.status, t
            return r.status, (json.loads(t) if t else None)
    except urllib.error.HTTPError as e:
        t = e.read().decode(errors='replace')
        try:
            return e.code, json.loads(t)
        except Exception:
            return e.code, t

def check(nom, cond, info=None):
    global ok, ko
    if cond:
        ok += 1; print('OK  ', nom)
    else:
        ko += 1; print('FAIL', nom, '->', str(info)[:500])

def q(**kw):
    return urllib.parse.urlencode(kw)

for _ in range(60):
    try:
        etat = call('GET', '/installation'); break
    except Exception:
        time.sleep(2)

# ---------- Premier lancement
check('état : à installer, mode bureau', etat[0] == 200 and etat[1] == {'aInstaller': True, 'modeBureau': True, 'modeServeur': False, 'installationIci': True}, etat)
r = call('POST', '/auth/login', {'email': ADMIN_EMAIL, 'motDePasse': ADMIN_MDP})
check('aucun compte par défaut', r[0] == 401, r)
r = call('POST', '/installation', {'nomEtablissement': 'Collège Test', 'nom': 'Directeur', 'email': 'dir@test.cm', 'motDePasse': 'court'})
check('mot de passe trop court -> 400', r[0] == 400, r)
inst = {'nomEtablissement': 'Collège Bilingue Test', 'nomEtablissementEn': 'Test Bilingual College', 'ville': 'Douala',
        'telephone': '699 00 00 00', 'nom': 'Directeur Test', 'email': 'Dir@Test.cm', 'motDePasse': 'MotDePasse2026'}
r = call('POST', '/installation', inst)
check('installation : compte créé et connecté', r[0] == 200 and r[1]['token'] and r[1]['user']['role'] == 'ADMIN', r)
A = r[1]['token']
r = call('POST', '/installation', dict(inst, email='autre@test.cm'))
check('seconde installation refusée -> 409', r[0] == 409, r)
check('état : installé', call('GET', '/installation')[1]['aInstaller'] is False)
r = call('POST', '/auth/login', {'email': 'dir@test.cm', 'motDePasse': 'MotDePasse2026'})
check('connexion avec le compte créé', r[0] == 200, r)
A = r[1]['token']
e = call('GET', '/etablissement', token=A)[1]
check('établissement vierge renseigné', e['nomFr'] == 'COLLÈGE BILINGUE TEST' and e['nomEn'] == 'TEST BILINGUAL COLLEGE'
      and e['ville'] == 'Douala' and e['telephone'] == '699 00 00 00' and not e['logo'], e)

# ---------- Données de base (H2)
annee = call('GET', '/annees/courante', token=A)[1]['libelle']
r = call('POST', '/classes', {'nom': '6e A', 'niveau': '6ème'}, A)
check('classe créée (H2)', r[0] == 200, r)
classe = r[1]['id']
r = call('POST', '/eleves', {'nom': 'Mbarga', 'prenom': 'Paul', 'sexe': 'M', 'dateNaissance': '2014-02-03', 'lieuNaissance': 'Yaoundé',
                             'nomParent': 'Mme Mbarga', 'telephoneParent': '677 11 22 33'}, A)
check('élève créé', r[0] == 200, r)
eleve = r[1]['id']
r = call('POST', '/inscriptions', {'eleveId': eleve, 'classeId': classe, 'anneeScolaire': annee, 'redoublant': False}, A)
check('inscription', r[0] == 200, r)
r = call('POST', '/matieres', {'nom': 'Mathématiques', 'groupe': 'SCIENTIFIQUE',
                               'classes': [{'classeId': classe, 'coefficient': 4, 'competence': 'Résoudre des problèmes'}]}, A)
check('matière avec coefficient', r[0] == 200, r)
mat = r[1]['id']
for seq, v in [('Séquence 1', 12), ('Séquence 2', 15)]:
    r = call('POST', '/notes', {'eleveId': eleve, 'matiereId': mat, 'valeur': v, 'sequence': seq, 'anneeScolaire': annee}, A)
    check('note ' + seq, r[0] == 200, r)
r = call('GET', '/bulletins?' + q(eleveId=eleve, trimestre='Trimestre 1', anneeScolaire=annee), token=A)
check('bulletin trimestre 1 (H2)', r[0] == 200 and r[1]['moyenneGenerale'] == 13.5 and r[1]['rang'] == 1, r)
base = {'eleveId': eleve, 'trimestre': 'Trimestre 1', 'anneeScolaire': annee, 'absencesJustifiees': 0, 'absencesNonJustifiees': 0,
        'retards': 0, 'discipline': '', 'appreciationGenerale': 'Bien', 'decision': '', 'exclusionJours': 0, 'consignesHeures': 0,
        'avertissementConduite': False, 'blameConduite': False}
r = call('POST', '/bulletins/generer-pdf', base, A, brut=True)
check('PDF bulletin (H2, pdf_data LONGBLOB)', r[0] == 200 and r[1][:4] == b'%PDF', r[:1] if r[0] == 200 else r)
if r[0] == 200: open(DOSSIER + 'bureau_bulletin.pdf', 'wb').write(r[1])
r = call('GET', '/dashboard/stats', token=A)
check('tableau de bord (requêtes d agrégat sur H2)', r[0] == 200, r)

# ---------- Sauvegardes
r = call('GET', '/sauvegardes', token=A)
check('liste : restauration possible', r[0] == 200 and r[1]['restaurationPossible'] is True, r)
r = call('POST', '/sauvegardes', {}, A)
check('sauvegarde H2 créée', r[0] == 200 and r[1]['nom'].endswith('.sql.gz') and r[1]['taille'] > 0, r)
nom = r[1]['nom']
contenu = call('GET', '/sauvegardes/' + nom, token=A, brut=True)[1]
script = gzip.decompress(contenu).decode('utf-8', errors='replace')
check('script H2 lisible', 'CREATE' in script and '"users"' in script.lower(), script[:300])

# Modifier puis restaurer
r = call('POST', '/eleves', {'nom': 'Apres', 'prenom': 'Sauvegarde', 'sexe': 'F', 'dateNaissance': '2014-01-01'}, A)
check('élève ajouté après la sauvegarde', r[0] == 200, r)
n_avant = len(call('GET', '/eleves', token=A)[1])
r = call('POST', '/sauvegardes/%s/restaurer' % nom, {}, A)
check('restauration', r[0] == 200 and r[1]['sauvegardeAvant'].startswith('avant-restauration'), r)
r = call('GET', '/eleves', token=A)
check('ancienne session refusée après restauration', r[0] == 401, r)
time.sleep(1.1)
A = call('POST', '/auth/login', {'email': 'dir@test.cm', 'motDePasse': 'MotDePasse2026'})[1]['token']
eleves = call('GET', '/eleves', token=A)[1]
check('données revenues à la sauvegarde', len(eleves) == n_avant - 1 and not any(x['nom'] == 'Apres' for x in eleves), (len(eleves), n_avant))
r = call('GET', '/bulletins?' + q(eleveId=eleve, trimestre='Trimestre 1', anneeScolaire=annee), token=A)
check('bulletin intact après restauration', r[0] == 200 and r[1]['moyenneGenerale'] == 13.5, r)

# Import d'un fichier
r = call('POST', '/sauvegardes/importer', token=A, octets=contenu)
check('import du même fichier', r[0] == 200, r)
time.sleep(1.1)
A = call('POST', '/auth/login', {'email': 'dir@test.cm', 'motDePasse': 'MotDePasse2026'})[1]['token']
malveillant = gzip.compress(('CREATE TABLE "PUBLIC"."users"(id INT);\nCREATE ALIAS EXEC AS \'String x(String s){return s;}\';\n').encode())
r = call('POST', '/sauvegardes/importer', token=A, octets=malveillant)
check('import refusé : instruction dangereuse', r[0] == 400, r)
r = call('POST', '/sauvegardes/importer', token=A, octets=b'pas un gzip')
check('import refusé : pas une sauvegarde', r[0] == 400, r)
r = call('POST', '/sauvegardes/importer', token=A, octets=gzip.compress(b'CREATE TABLE t(id INT);\n'))
check('import refusé : pas une base de l application', r[0] == 400, r)
check('données toujours là après refus', len(call('GET', '/eleves', token=A)[1]) == n_avant - 1)
r = call('POST', '/sauvegardes/../x/restaurer', {}, A)
check('nom de sauvegarde hors dossier refusé', r[0] in (400, 404), r)

# Reçu de paiement sans logo par défaut
print('\n%d OK, %d FAIL' % (ok, ko))
sys.exit(1 if ko else 0)
