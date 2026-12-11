import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from commun import SORTIE, ADMIN_EMAIL, ADMIN_MDP, URL_MYSQL, URL_BUREAU, JAVA, JAR, WEB, PROJET
import json, urllib.request, urllib.error, urllib.parse, sys, time, io

BASE = URL_MYSQL
ok = ko = 0

def call(method, path, body=None, token=None, brut=False):
    req = urllib.request.Request(BASE + path, method=method,
                                 data=json.dumps(body).encode() if body is not None else None)
    req.add_header('Content-Type', 'application/json')
    if token:
        req.add_header('Authorization', 'Bearer ' + token)
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            t = r.read()
            if brut:
                return r.status, t, r.headers.get('Content-Type')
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
        ko += 1; print('FAIL', nom, '->', str(info)[:400])

def q(**kw):
    return urllib.parse.urlencode(kw)

for _ in range(40):
    try:
        A = call('POST', '/auth/login', {'email': ADMIN_EMAIL, 'motDePasse': ADMIN_MDP})[1]['token']; break
    except Exception:
        time.sleep(3)

annee = call('GET', '/annees/courante', token=A)[1]['libelle']
eleves = call('GET', '/classes/3/eleves', token=A)[1]
e = eleves[0]['id']
matiere = next(m for m in call('GET', '/matieres', token=A)[1] if m['classes'] and any(a['classeId'] == 3 for a in m['classes']))
mid = matiere['id']

# Préparer deux notes : Séquence 5 = 8, Séquence 6 = 14 (moyenne trimestre 3 = 11)
creees = []
for seq, val in [('Séquence 5', 8), ('Séquence 6', 14)]:
    notes = [n for n in call('GET', '/notes?' + q(anneeScolaire=annee), token=A)[1]
             if n['eleveId'] == e and n['matiereId'] == mid and n['sequence'] == seq]
    if notes:
        r = call('PUT', '/notes/%d' % notes[0]['id'], {'eleveId': e, 'matiereId': mid, 'valeur': val, 'sequence': seq, 'anneeScolaire': annee}, A)
    else:
        r = call('POST', '/notes', {'eleveId': e, 'matiereId': mid, 'valeur': val, 'sequence': seq, 'anneeScolaire': annee}, A)
        if r[0] == 200: creees.append(r[1]['id'])
    check('note %s = %s' % (seq, val), r[0] == 200, r)

def ligne(b):
    return next(l for l in b['matieres'] if l['matiere'] == matiere['nom'])

r = call('GET', '/bulletins?' + q(eleveId=e, trimestre='Séquence 5', anneeScolaire=annee), token=A)
check('bulletin Séquence 5', r[0] == 200 and r[1]['sequences'] == ['Séquence 5'] and ligne(r[1])['note'] == 8.0, r)
r = call('GET', '/bulletins?' + q(eleveId=e, trimestre='Séquence 6', anneeScolaire=annee), token=A)
check('bulletin Séquence 6', r[0] == 200 and ligne(r[1])['note'] == 14.0, r)
r = call('GET', '/bulletins?' + q(eleveId=e, trimestre='Trimestre 3', anneeScolaire=annee), token=A)
check('bulletin Trimestre 3 = moyenne des 2 séquences', r[0] == 200 and ligne(r[1])['note'] == 11.0
      and ligne(r[1])['notesSequences'] == [8.0, 14.0] and r[1]['sequences'] == ['Séquence 5', 'Séquence 6'], r)
check('coefficient de la classe appliqué', ligne(r[1])['total'] == round(11.0 * ligne(r[1])['coefficient'], 2), ligne(r[1]))
r = call('GET', '/bulletins?' + q(eleveId=e, trimestre='Semestre 1', anneeScolaire=annee), token=A)
check('période invalide -> 400', r[0] == 400, r)

# Infos + PDF d'une séquence
base = {'eleveId': e, 'trimestre': 'Séquence 5', 'anneeScolaire': annee, 'absencesJustifiees': None,
        'absencesNonJustifiees': None, 'retards': 0, 'discipline': 'Bonne', 'appreciationGenerale': 'Test', 'decision': ''}
r = call('PUT', '/bulletins/infos', base, A); check('infos Séquence 5 enregistrées', r[0] == 200 and r[1]['trimestre'] == 'Séquence 5', r)
r = call('POST', '/bulletins/generer-pdf', base, A, brut=True)
check('PDF Séquence 5', r[0] == 200 and r[1][:4] == b'%PDF', r[:1])
open(SORTIE + r'/sequence5.pdf', 'wb').write(r[1]) if r[0] == 200 else None
base_t = dict(base, trimestre='Trimestre 3')
r = call('POST', '/bulletins/generer-pdf', base_t, A, brut=True)
check('PDF Trimestre 3', r[0] == 200 and r[1][:4] == b'%PDF', r[:1])
open(SORTIE + r'/trimestre3.pdf', 'wb').write(r[1]) if r[0] == 200 else None
r = call('GET', '/bulletins/classe/3/pdf-lot?' + q(trimestre='Séquence 6', anneeScolaire=annee), token=A, brut=True)
check('lot classe Séquence 6 (zip)', r[0] == 200 and r[1][:2] == b'PK', r[:1])

# Décisions
r = call('GET', '/bulletins/decisions?' + q(classeId=3, trimestre='Séquence 5', anneeScolaire=annee), token=A)
check('classement d une séquence', r[0] == 200 and len(r[1]) > 0, r)
r = call('PUT', '/bulletins/decisions', {'classeId': 3, 'trimestre': 'Séquence 5', 'anneeScolaire': annee, 'decisions': []}, A)
check('décisions par séquence refusées -> 400', r[0] == 400, r)

for nid in creees:
    call('DELETE', '/notes/%d' % nid, token=A)
print('\n%d OK, %d FAIL' % (ok, ko))
sys.exit(1 if ko else 0)
