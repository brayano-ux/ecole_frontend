import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from commun import SORTIE, ADMIN_EMAIL, ADMIN_MDP, URL_MYSQL, URL_BUREAU, JAVA, JAR, WEB, PROJET
import json, urllib.request, urllib.error, urllib.parse, time, io, base64, zipfile, sys
from PIL import Image, ImageDraw

BASE = URL_MYSQL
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

for _ in range(60):
    try:
        A = call('POST', '/auth/login', {'email': ADMIN_EMAIL, 'motDePasse': ADMIN_MDP})[1]['token']; break
    except Exception:
        time.sleep(3)

annee = call('GET', '/annees/courante', token=A)[1]['libelle']
eleves = call('GET', '/classes/3/eleves', token=A)[1]
e = eleves[0]['id']

# photo de test : silhouette sur fond bleu, en JPEG
img = Image.new('RGB', (480, 600), (120, 160, 210))
d = ImageDraw.Draw(img)
d.ellipse((160, 90, 320, 270), fill=(240, 205, 170))
d.rectangle((110, 300, 370, 600), fill=(40, 60, 110))
buf = io.BytesIO(); img.save(buf, 'JPEG', quality=85)
photo = 'data:image/jpeg;base64,' + base64.b64encode(buf.getvalue()).decode()

# ---------------------------------------------------------------- photo
s, r = call('PUT', f'/eleves/{e}/photo', {'image': 'data:text/html;base64,PGI+'}, A)
check('photo : type refusé', s == 400, (s, r))
s, r = call('PUT', f'/eleves/{e}/photo', {'image': 'data:image/png;base64,' + 'A' * (1500 * 1024)}, A)
check('photo : trop lourde refusée', s == 400, (s, r))
s, r = call('PUT', f'/eleves/{e}/photo', {'image': photo}, A)
check('photo : enregistrée', s == 200 and r['aPhoto'] is True, (s, r))
s, r = call('GET', f'/eleves/{e}/photo', token=A)
check('photo : relue identique', s == 200 and r['image'] == photo, s)
s, r = call('GET', f'/eleves/{e}', token=A)
check('fiche : aPhoto', s == 200 and r['aPhoto'] is True, r)
s, liste = call('GET', '/eleves', token=A)
check('liste : aPhoto sans image', s == 200 and any(x['id'] == e and x['aPhoto'] for x in liste)
      and 'photo' not in liste[0], liste[:1])
s, r = call('PUT', f'/eleves/{e}/photo', {'image': photo})
check('photo : refusée sans connexion', s in (401, 403), s)

# ---------------------------------------------------------------- groupe professionnel
mats = call('GET', '/matieres', token=A)[1]
de_classe = [m for m in mats if m['classes'] and any(a['classeId'] == 3 for a in m['classes'])]
pro = de_classe[-1]
ancien_groupe = pro.get('groupe') or 'COMPLEMENTAIRE'
s, r = call('PUT', f"/matieres/{pro['id']}", {'nom': pro['nom'], 'groupe': 'PROFESSIONNEL'}, A)
check('matière : groupe PROFESSIONNEL accepté', s == 200 and r['groupe'] == 'PROFESSIONNEL', (s, r))
s, r = call('PUT', f"/matieres/{pro['id']}", {'nom': pro['nom'], 'groupe': 'INCONNU'}, A)
check('matière : groupe inconnu refusé', s == 400, (s, r))

# ---------------------------------------------------------------- bulletin calculé
s, b = call('GET', '/bulletins?' + q(eleveId=e, trimestre='Trimestre 1', anneeScolaire=annee), token=A)
check('bulletin : photo incluse', s == 200 and b['photo'] == photo, s)
check('bulletin : 3 rappels de trimestres', len(b['rappelsTrimestres']) == 3, b.get('rappelsTrimestres'))
check('bulletin : nombre d\'admis', isinstance(b['nombreAdmis'], int), b.get('nombreAdmis'))
tech = {g['groupe']: g for g in b['groupesTechniques']}
check('bulletin : groupes techniques', 'PROFESSIONNEL' in tech or not any(m['matiere'] == pro['nom'] and m['note'] is not None for m in b['matieres']), list(tech))
notees = [m for m in b['matieres'] if m['note'] is not None]
somme = sum(g['totalCoefficients'] for g in b['groupesTechniques'])
check('bulletin : coefs techniques = total', somme == b['totalCoefficients'], (somme, b['totalCoefficients']))
check('bulletin : stats de classe par groupe', all(g['moyenneMin'] is not None and g['moyenneMin'] <= g['moyenneMax'] for g in b['groupesTechniques']), b['groupesTechniques'])
check('bulletin : sous-totaux généraux inchangés', sum(g['totalCoefficients'] for g in b['groupes']) == b['totalCoefficients'], b['groupes'])
absentes = [m for m in b['matieres'] if m['note'] is None]
print('     matières sans note :', [(m['matiere'], m['appreciation']) for m in absentes])
check('bulletin : matières sans note hors totaux', all(m['total'] is None and m['appreciation'] in ('Absent', 'Non évalué') for m in absentes), absentes)

# ---------------------------------------------------------------- PDF
base_req = {'eleveId': e, 'trimestre': 'Trimestre 1', 'anneeScolaire': annee, 'absencesJustifiees': 4,
            'absencesNonJustifiees': 2, 'retards': 1, 'discipline': 'Aucune sanction.', 'appreciationGenerale': 'Bon trimestre',
            'decision': 'Travail satisfaisant', 'exclusionJours': 0, 'consignesHeures': 2,
            'avertissementConduite': False, 'blameConduite': False, 'exclusionDefinitive': True}
for modele, fichier in (('TECHNIQUE', 'tech_trimestre1.pdf'), ('GENERAL', 'general_trimestre1.pdf')):
    s, pdf, typ = call('POST', '/bulletins/generer-pdf', dict(base_req, modele=modele), A, brut=True)
    check(f'PDF {modele}', s == 200 and pdf[:4] == b'%PDF', (s, pdf[:200]))
    if s == 200: open(SORTIE + '\\' + fichier, 'wb').write(pdf)
s, pdf, typ = call('POST', '/bulletins/generer-pdf', dict(base_req, modele=None), A, brut=True)
check('PDF sans modèle = général', s == 200 and pdf[:4] == b'%PDF', s)
s, r = call('POST', '/bulletins/generer-pdf', dict(base_req, modele='XYZ'), A)
check('PDF modèle inconnu refusé', s == 400, (s, r))
s, inf = call('GET', '/bulletins/infos?' + q(eleveId=e, trimestre='Trimestre 1', anneeScolaire=annee), token=A)
check('infos : exclusion définitive enregistrée', inf['exclusionDefinitive'] is True, inf)
call('PUT', '/bulletins/infos', dict(base_req, exclusionDefinitive=False), A)

for periode, fichier in (('Annuel', 'tech_annuel.pdf'), ('Séquence 1', 'tech_sequence1.pdf')):
    s, pdf, typ = call('POST', '/bulletins/generer-pdf', dict(base_req, trimestre=periode, modele='TECHNIQUE', exclusionDefinitive=False, decision=''), A, brut=True)
    check(f'PDF technique {periode}', s == 200 and pdf[:4] == b'%PDF', (s, pdf[:200]))
    if s == 200: open(SORTIE + '\\' + fichier, 'wb').write(pdf)

t0 = time.time()
s, z, typ = call('GET', '/bulletins/classe/3/pdf-lot?' + q(trimestre='Trimestre 1', anneeScolaire=annee, modele='TECHNIQUE'), token=A, brut=True)
duree = time.time() - t0
ok_zip = s == 200
if ok_zip:
    noms = zipfile.ZipFile(io.BytesIO(z)).namelist()
    ok_zip = len(noms) == len(eleves)
check(f'ZIP classe technique ({duree:.1f} s)', ok_zip, s)
s, r = call('GET', '/bulletins/classe/3/pdf-lot?' + q(trimestre='Trimestre 1', anneeScolaire=annee, modele='nope'), token=A)
check('ZIP modèle inconnu refusé', s == 400, s)

# ---------------------------------------------------------------- suppression de la photo
s, r = call('DELETE', f'/eleves/{e}/photo', token=A)
check('photo : supprimée', s == 200 and r['aPhoto'] is False, (s, r))
s, b2 = call('GET', '/bulletins?' + q(eleveId=e, trimestre='Trimestre 1', anneeScolaire=annee), token=A)
check('bulletin sans photo', b2['photo'] is None, b2.get('photo'))
s, pdf, typ = call('POST', '/bulletins/generer-pdf', dict(base_req, modele='GENERAL', exclusionDefinitive=False), A, brut=True)
check('PDF général sans photo', s == 200 and pdf[:4] == b'%PDF', s)
# on remet la photo pour les essais dans l'application
call('PUT', f'/eleves/{e}/photo', {'image': photo}, A)

# groupe d'origine
call('PUT', f"/matieres/{pro['id']}", {'nom': pro['nom'], 'groupe': ancien_groupe}, A)
print(f'\n{ok} OK, {ko} FAIL — matière passée en professionnel puis rétablie : {pro["nom"]} ({ancien_groupe})')
sys.exit(1 if ko else 0)
