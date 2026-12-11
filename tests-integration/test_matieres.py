import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from commun import SORTIE, ADMIN_EMAIL, ADMIN_MDP, URL_MYSQL, URL_BUREAU, JAVA, JAR, WEB, PROJET
import json, urllib.request, urllib.error, datetime, sys, time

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

for _ in range(40):
    try:
        A = call('POST', '/auth/login', {'email': ADMIN_EMAIL, 'motDePasse': ADMIN_MDP})[1]['token']; break
    except Exception:
        time.sleep(3)

classes = call('GET', '/classes', token=A)[1]
c1, c2 = classes[0]['id'], classes[1]['id']
nom = 'Physique T' + datetime.datetime.now().strftime('%H%M%S')

r = call('POST', '/matieres', {'nom': nom, 'groupe': 'SCIENTIFIQUE'}, A); check('creation sans classe -> 400', r[0] == 400, r)
r = call('POST', '/matieres', {'nom': nom, 'classes': [{'classeId': c1, 'coefficient': 2}]}, A)
check('creation sans groupe -> 400', r[0] == 400 and 'groupe' in str(r[1]), r)
r = call('POST', '/matieres', {'nom': nom, 'groupe': 'AUTRE', 'classes': [{'classeId': c1, 'coefficient': 2}]}, A)
check('groupe inconnu -> 400', r[0] == 400, r)
r = call('POST', '/matieres', {'nom': nom, 'groupe': 'SCIENTIFIQUE', 'classes': [{'classeId': c1, 'coefficient': 4}, {'classeId': c1, 'coefficient': 2}]}, A)
check('classe en double -> 400', r[0] == 400, r)
r = call('POST', '/matieres', {'nom': nom, 'groupe': 'SCIENTIFIQUE', 'classes': [{'classeId': c1, 'coefficient': 25}]}, A)
check('coefficient 25 -> 400', r[0] == 400, r)
r = call('POST', '/matieres', {'nom': nom, 'groupe': 'technique', 'classes': [{'classeId': c1, 'coefficient': 4, 'enseignantId': 2}, {'classeId': c2, 'coefficient': 2}]}, A)
check('creation avec 2 classes', r[0] == 200 and sorted(a['coefficient'] for a in r[1]['classes']) == [2, 4], r)
check('groupe enregistre (majuscules)', r[0] == 200 and r[1]['groupe'] == 'TECHNIQUE', r)
mid = r[1]['id'] if r[0] == 200 else None
r = call('POST', '/matieres', {'nom': nom.upper(), 'groupe': 'DIVERS', 'classes': [{'classeId': c1, 'coefficient': 1}]}, A)
check('nom deja pris -> 409', r[0] == 409, r)

if mid:
    r = call('GET', '/affectations?classeId=%d' % c1, token=A)
    check('visible dans Affecter (classe 1, coef 4)', any(a['matiereId'] == mid and a['coefficient'] == 4 for a in r[1]), r)
    r = call('GET', '/matieres', token=A)
    m = next(x for x in r[1] if x['id'] == mid)
    check('liste : coefficients par classe', len(m['classes']) == 2, m)
    for g in ('GENERAL', 'TECHNIQUE', 'SCIENTIFIQUE', 'PROFESSIONNEL', 'COMPLEMENTAIRE', 'DIVERS', 'LITTERAIRE'):
        r = call('PUT', '/matieres/%d' % mid, {'nom': nom, 'groupe': g}, A)
        check('groupe %s accepte' % g, r[0] == 200 and r[1]['groupe'] == g, r)
    r = call('PUT', '/matieres/%d' % mid, {'nom': nom}, A)
    check('modification sans groupe -> 400', r[0] == 400, r)
    r = call('PUT', '/matieres/%d' % mid, {'nom': nom, 'groupe': 'SCIENTIFIQUE', 'classes': [{'classeId': c1, 'coefficient': 5}]}, A)
    check('modif : coef 5 en classe 1, classe 2 retiree', r[0] == 200 and len(r[1]['classes']) == 1 and r[1]['classes'][0]['coefficient'] == 5, r)
    r = call('PUT', '/matieres/%d' % mid, {'nom': nom + ' B', 'groupe': 'SCIENTIFIQUE'}, A)
    check('modif du nom seul conserve les classes', r[0] == 200 and len(r[1]['classes']) == 1, r)
    # note saisie -> on ne peut plus retirer la classe
    eleves = call('GET', '/classes/%d/eleves' % c1, token=A)[1]
    if eleves:
        n = call('POST', '/notes', {'eleveId': eleves[0]['id'], 'matiereId': mid, 'valeur': 11, 'sequence': 'Séquence 1'}, A)
        check('note saisie dans la nouvelle matiere', n[0] == 200 and n[1]['coefficient'] == 5, n)
        r = call('PUT', '/matieres/%d' % mid, {'nom': nom, 'groupe': 'SCIENTIFIQUE', 'classes': [{'classeId': c2, 'coefficient': 3}]}, A)
        check('retirer une classe avec notes -> 409', r[0] == 409, r)
        r = call('DELETE', '/matieres/%d' % mid, token=A); check('supprimer matiere avec notes -> 409', r[0] == 409, r)
        if n[0] == 200:
            call('DELETE', '/notes/%d' % n[1]['id'], token=A)
    r = call('DELETE', '/matieres/%d' % mid, token=A); check('supprimer (affectations comprises)', r[0] in (200, 204), r)
    r = call('GET', '/affectations?classeId=%d' % c1, token=A)
    check('plus d affectation orpheline', not any(a['matiereId'] == mid for a in r[1]), r)

print('\n%d OK, %d FAIL' % (ok, ko))
sys.exit(1 if ko else 0)
