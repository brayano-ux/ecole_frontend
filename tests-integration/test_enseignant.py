import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from commun import SORTIE, ADMIN_EMAIL, ADMIN_MDP, URL_MYSQL, URL_BUREAU, JAVA, JAR, WEB, PROJET
import json, urllib.request, urllib.error, datetime, sys

BASE = URL_MYSQL
ok = ko = 0

def call(method, path, body=None, token=None):
    req = urllib.request.Request(BASE + path, method=method,
                                 data=json.dumps(body).encode() if body is not None else None)
    req.add_header('Content-Type', 'application/json')
    if token:
        req.add_header('Authorization', 'Bearer ' + token)
    try:
        with urllib.request.urlopen(req, timeout=20) as r:
            t = r.read().decode()
            return r.status, (json.loads(t) if t else None)
    except urllib.error.HTTPError as e:
        t = e.read().decode()
        try:
            return e.code, json.loads(t)
        except Exception:
            return e.code, t

def check(nom, cond, info=None):
    global ok, ko
    if cond:
        ok += 1; print('OK  ', nom)
    else:
        ko += 1; print('FAIL', nom, '->', str(info)[:300])

A = call('POST', '/auth/login', {'email': ADMIN_EMAIL, 'motDePasse': ADMIN_MDP})[1]['token']

# --- Niveaux
r = call('GET', '/classes/niveaux', token=A); check('niveaux harmonises', r[1] == ['6ème', '5ème'], r)
r = call('POST', '/classes', {'nom': 'Test 4e', 'niveau': ' 4 e '}, A); check('nouvelle classe "4 e" -> 4ème', r[0] == 200 and r[1]['niveau'] == '4ème', r)
if r[0] == 200: call('DELETE', '/classes/%d' % r[1]['id'], token=A)
r = call('GET', '/frais', token=A); check('frais 6ème conserve', any(f['niveau'] == '6ème' and f['montant'] == 100000 for f in r[1]), r)

# --- Comptes enseignant
mail = 'prof.%s@test.local' % datetime.datetime.now().strftime('%H%M%S')
r = call('POST', '/comptes', {'nom': 'Paul Ngo', 'email': mail, 'role': 'ENSEIGNANT', 'motDePasse': 'MotDePasse123'}, A)
check('compte enseignant sans fiche -> 400', r[0] == 400, r)
r = call('POST', '/comptes', {'nom': 'Paul Ngo', 'email': mail, 'role': 'ENSEIGNANT', 'enseignantId': 2, 'motDePasse': 'MotDePasse123'}, A)
check('compte enseignant relie a la fiche 2', r[0] == 200 and r[1]['enseignantId'] == 2 and r[1]['enseignantNom'], r)
compte_id = r[1]['id'] if r[0] == 200 else None
r = call('POST', '/comptes', {'nom': 'Autre', 'email': 'x' + mail, 'role': 'ENSEIGNANT', 'enseignantId': 2, 'motDePasse': 'MotDePasse123'}, A)
check('meme fiche pour un 2e compte -> 409', r[0] == 409, r)
r = call('DELETE', '/enseignants/2', token=A); check('suppression fiche reliee -> 409', r[0] == 409, r)

E = call('POST', '/auth/login', {'email': mail, 'motDePasse': 'MotDePasse123'})[1]['token']
r = call('GET', '/auth/me', token=E); check('/me renvoie enseignantId', r[1].get('enseignantId') == 2, r)

# --- Notes
eleves3 = call('GET', '/classes/3/eleves', token=A)[1]
eleves1 = call('GET', '/classes/1/eleves', token=A)[1] or call('GET', '/classes/2/eleves', token=A)[1]
matieres = call('GET', '/matieres', token=A)[1]
autre_matiere = next(m['id'] for m in matieres if m['id'] != 6)
seq = 'Séquence 6'
if eleves3:
    e3 = eleves3[0]['id']
    for k in range(1, 7):
        seq = 'Séquence %d' % k
        r = call('POST', '/notes', {'eleveId': e3, 'matiereId': 6, 'valeur': 12, 'sequence': seq}, E)
        if r[0] != 409: break
    check('note dans sa classe/matiere -> 200', r[0] == 200, r)
    note_id = r[1]['id'] if r[0] == 200 else None
    r = call('POST', '/notes', {'eleveId': e3, 'matiereId': autre_matiere, 'valeur': 12, 'sequence': seq}, E)
    check('autre matiere -> 403', r[0] == 403, r)
    if note_id:
        r = call('PUT', '/notes/%d' % note_id, {'eleveId': e3, 'matiereId': 6, 'valeur': 14, 'sequence': seq}, E)
        check('modifier sa note -> 200', r[0] == 200 and r[1]['valeur'] == 14, r)
    r = call('GET', '/notes', token=E)
    check('liste notes limitee a la classe 3', r[0] == 200 and all(n['classeNom'] == eleves3 and True or True for n in r[1]) and
          all(n['eleveId'] in [x['id'] for x in eleves3] for n in r[1]), r)
    if note_id:
        r = call('DELETE', '/notes/%d' % note_id, token=E); check('supprimer sa note -> 200', r[0] in (200, 204), r)
else:
    check('eleves en classe 3 pour tester', False, 'aucun eleve')
if eleves1:
    r = call('POST', '/notes', {'eleveId': eleves1[0]['id'], 'matiereId': 6, 'valeur': 12, 'sequence': seq}, E)
    check('eleve d une autre classe -> 403', r[0] == 403, r)

# --- Absences
today = datetime.date.today().isoformat()
r = call('GET', '/absences/appel?classeId=1&date=' + today, token=E); check('appel autre classe -> 403', r[0] == 403, r)
r = call('GET', '/absences/appel?classeId=3&date=' + today, token=E); check('appel sa classe -> 200', r[0] == 200, r)

# --- Admin non limite
r = call('GET', '/notes', token=A); check('admin voit toutes les notes', r[0] == 200, r)

# --- Nettoyage
if compte_id:
    call('DELETE', '/comptes/%d' % compte_id, token=A)
print('\n%d OK, %d FAIL' % (ok, ko))
sys.exit(1 if ko else 0)
