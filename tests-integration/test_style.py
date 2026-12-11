import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from commun import SORTIE, ADMIN_EMAIL, ADMIN_MDP, URL_MYSQL, URL_BUREAU, JAVA, JAR, WEB, PROJET
import json, urllib.request, urllib.error, urllib.parse, sys, time, base64

BASE = URL_MYSQL
DOSSIER = SORTIE + os.sep
ok = ko = 0

def call(method, path, body=None, token=None, brut=False):
    req = urllib.request.Request(BASE + path, method=method,
                                 data=json.dumps(body).encode() if body is not None else None)
    req.add_header('Content-Type', 'application/json')
    if token:
        req.add_header('Authorization', 'Bearer ' + token)
    try:
        with urllib.request.urlopen(req, timeout=120) as r:
            t = r.read()
            if brut:
                return r.status, t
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
        ko += 1; print('FAIL', nom, '->', str(info)[:500])

def q(**kw):
    return urllib.parse.urlencode(kw)

for _ in range(40):
    try:
        A = call('POST', '/auth/login', {'email': ADMIN_EMAIL, 'motDePasse': ADMIN_MDP})[1]['token']; break
    except Exception:
        time.sleep(3)
annee = call('GET', '/annees/courante', token=A)[1]['libelle']
e = call('GET', '/classes/3/eleves', token=A)[1][0]['id']

# ---------- Établissement
r = call('GET', '/etablissement', token=A)
check('GET établissement', r[0] == 200 and r[1]['nomFr'], r)
etab = r[1]
nouv = dict(etab, nomEn='MOTHER ROSA BILINGUAL POLYVALENT INSTITUTE', delegationRegionaleFr='DÉLÉGATION RÉGIONALE DU CENTRE',
            delegationRegionaleEn='REGIONAL DELEGATION OF CENTRE', delegationDepartementaleFr='DÉLÉGATION DÉPARTEMENTALE DU MFOUNDI',
            delegationDepartementaleEn='DIVISIONAL DELEGATION OF MFOUNDI', ville='Yaoundé', telephone='653 238 113',
            chefTitre='Le Principal', chefNom='M. Test')
r = call('PUT', '/etablissement', nouv, A)
check('PUT établissement', r[0] == 200 and r[1]['ville'] == 'Yaoundé', r)
r = call('PUT', '/etablissement', dict(nouv, seuilEncouragement=11), A)
check('seuils incohérents -> 400', r[0] == 400, r)
r = call('PUT', '/etablissement/logo', {'image': 'data:image/svg+xml;base64,AAAA'}, A)
check('image svg refusée -> 400', r[0] == 400, r)
png = open(os.path.join(PROJET, 'src', 'main', 'resources', 'images', 'image2.png'), 'rb').read()
r = call('PUT', '/etablissement/cachet', {'image': 'data:image/png;base64,' + base64.b64encode(png).decode()}, A)
check('cachet PNG accepté', r[0] == 200 and r[1]['cachet'].startswith('data:image/png'), str(r)[:200])
r = call('PUT', '/etablissement/cachet', {'image': ''}, A)
check('cachet réinitialisé', r[0] == 200 and not r[1]['cachet'], str(r)[:200])

# ---------- Groupe et compétence d'une matière de la classe 3
mat = next(m for m in call('GET', '/matieres', token=A)[1] if any(a['classeId'] == 3 for a in m['classes']))
classes = [{'classeId': a['classeId'], 'coefficient': a['coefficient'], 'enseignantId': a.get('enseignantId'),
            'competence': 'Résoudre des problèmes' if a['classeId'] == 3 else a.get('competence')} for a in mat['classes']]
r = call('PUT', '/matieres/%d' % mat['id'], {'nom': mat['nom'], 'groupe': 'SCIENTIFIQUE', 'classes': classes}, A)
check('matière -> scientifique + compétence', r[0] == 200 and r[1]['groupe'] == 'SCIENTIFIQUE'
      and next(a for a in r[1]['classes'] if a['classeId'] == 3)['competence'] == 'Résoudre des problèmes', r)
r = call('PUT', '/matieres/%d' % mat['id'], {'nom': mat['nom'], 'groupe': 'SPORT', 'classes': classes}, A)
check('groupe invalide -> 400', r[0] == 400, r)

# ---------- Bulletins
def ligne(b):
    return next(l for l in b['matieres'] if l['matiere'] == mat['nom'])

r = call('GET', '/bulletins?' + q(eleveId=e, trimestre='Trimestre 3', anneeScolaire=annee), token=A)
b = r[1]
check('trimestre : titre et colonnes', r[0] == 200 and b['titre'] == 'BULLETIN DE NOTES DU 3e TRIMESTRE'
      and b['colonnes'] == ['Séq. 5', 'Séq. 6'], r)
l = ligne(b)
check('ligne : groupe, compétence, cote, obs, rang, min/max', l['groupe'] == 'SCIENTIFIQUE' and l['competence'] == 'Résoudre des problèmes'
      and l['cote'] and l['observation'] and l['rang'] >= 1 and l['moyenneMin'] <= l['note'] <= l['moyenneMax'], l)
check('sous-totaux par groupe', any(g['groupe'] == 'SCIENTIFIQUE' for g in b['groupes'])
      and abs(sum(g['totalPoints'] for g in b['groupes']) - b['totalPoints']) < 0.05, b['groupes'])
check('rappels du trimestre = 2 séquences', [x['libelle'] for x in b['rappels']] == ['Séquence 5', 'Séquence 6'], b['rappels'])
m = b['moyenneGenerale']
check('mérites cohérents avec la moyenne', b['merites']['tableauHonneur'] == (m >= nouv['seuilTableauHonneur'])
      and b['merites']['blameTravail'] == (m < nouv['seuilBlame']), (m, b['merites']))
check('parent / taux de réussite présents', 'nomParent' in b and b['tauxReussite'] is not None, b)

r = call('GET', '/bulletins?' + q(eleveId=e, trimestre='Annuel', anneeScolaire=annee), token=A)
check('annuel : 3 colonnes trimestre', r[0] == 200 and r[1]['titre'] == 'BULLETIN DE NOTES ANNUEL'
      and r[1]['colonnes'] == ['Trim. 1', 'Trim. 2', 'Trim. 3'] and len(r[1]['rappels']) == 3, r)
r = call('GET', '/bulletins?' + q(eleveId=e, trimestre='Séquence 2', anneeScolaire=annee), token=A)
check('séquence : titre', r[0] == 200 and r[1]['titre'] == 'BULLETIN DE NOTES DE LA 2e SÉQUENCE' and r[1]['rappels'] == [], r)

# ---------- Discipline
base = {'eleveId': e, 'trimestre': 'Trimestre 3', 'anneeScolaire': annee, 'absencesJustifiees': 2,
        'absencesNonJustifiees': 3, 'retards': 1, 'discipline': 'Bonne conduite', 'appreciationGenerale': 'Bon trimestre',
        'decision': 'ADMIS(E) EN CLASSE SUPÉRIEURE', 'exclusionJours': 1, 'consignesHeures': 4,
        'avertissementConduite': True, 'blameConduite': False}
r = call('PUT', '/bulletins/infos', base, A)
check('discipline enregistrée', r[0] == 200 and r[1]['consignesHeures'] == 4 and r[1]['exclusionJours'] == 1
      and r[1]['avertissementConduite'] is True and r[1]['blameConduite'] is False, r)
r = call('PUT', '/bulletins/infos', dict(base, consignesHeures=-1), A)
check('consignes négatives -> 400', r[0] == 400, r)
r = call('GET', '/bulletins/infos?' + q(eleveId=e, trimestre='Annuel', anneeScolaire=annee), token=A)
check('annuel reprend la décision du 3e trimestre', r[0] == 200 and r[1]['decision'] == 'ADMIS(E) EN CLASSE SUPÉRIEURE', r)

# ---------- PDF
for periode, fichier in [('Trimestre 3', 'style_trimestre3.pdf'), ('Annuel', 'style_annuel.pdf'), ('Séquence 5', 'style_sequence5.pdf')]:
    r = call('POST', '/bulletins/generer-pdf', dict(base, trimestre=periode, decision='' if periode != 'Trimestre 3' else base['decision']), A, brut=True)
    check('PDF ' + periode, r[0] == 200 and r[1][:4] == b'%PDF', r[:1] if r[0] == 200 else r)
    if r[0] == 200:
        open(DOSSIER + fichier, 'wb').write(r[1])
r = call('GET', '/bulletins/classe/3/pdf-lot?' + q(trimestre='Annuel', anneeScolaire=annee), token=A, brut=True)
check('lot classe annuel (zip)', r[0] == 200 and r[1][:2] == b'PK', r[:1] if r[0] == 200 else r)
r = call('PUT', '/bulletins/decisions', {'classeId': 3, 'trimestre': 'Annuel', 'anneeScolaire': annee, 'decisions': []}, A)
check('décisions « Annuel » refusées -> 400', r[0] == 400, r)

print('\n%d OK, %d FAIL' % (ok, ko))
sys.exit(1 if ko else 0)
