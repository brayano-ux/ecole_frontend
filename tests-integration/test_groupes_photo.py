"""Groupes de matières sur les deux modèles de bulletin, et photo de l'élève sur le bulletin.
Base de TEST MySQL : utilise la classe de démonstration la plus fournie en matières.
Les groupes d'origine des matières et la photo d'origine de l'élève sont rétablis à la fin."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from commun import SORTIE, ADMIN_EMAIL, ADMIN_MDP, URL_MYSQL
import base64, json, time, urllib.error, urllib.parse, urllib.request, zlib, re

BASE = URL_MYSQL
ok = ko = 0
GROUPES = ['LITTERAIRE', 'GENERAL', 'SCIENTIFIQUE', 'TECHNIQUE', 'PROFESSIONNEL', 'COMPLEMENTAIRE', 'DIVERS']
LIBELLES = {'GENERAL': "MATIÈRES D'ENSEIGNEMENT GÉNÉRAL", 'LITTERAIRE': 'MATIÈRES LITTÉRAIRES',
            'SCIENTIFIQUE': 'MATIÈRES SCIENTIFIQUES', 'TECHNIQUE': "MATIÈRES D'ENSEIGNEMENT TECHNIQUE",
            'PROFESSIONNEL': 'MATIÈRES PROFESSIONNELLES', 'COMPLEMENTAIRE': 'MATIÈRES COMPLÉMENTAIRES',
            'DIVERS': 'MATIÈRES DIVERSES'}
# regroupement du modèle technique (3 blocs)
TECH = {'GENERAL': 'GENERAL', 'LITTERAIRE': 'GENERAL', 'SCIENTIFIQUE': 'GENERAL', 'TECHNIQUE': 'PROFESSIONNEL',
        'PROFESSIONNEL': 'PROFESSIONNEL', 'COMPLEMENTAIRE': 'DIVERS', 'DIVERS': 'DIVERS'}


def call(method, path, body=None, token=None, brut=False):
    req = urllib.request.Request(BASE + path, method=method, data=json.dumps(body).encode() if body is not None else None)
    req.add_header('Content-Type', 'application/json')
    if token: req.add_header('Authorization', 'Bearer ' + token)
    try:
        with urllib.request.urlopen(req, timeout=120) as r:
            t = r.read()
            return (r.status, t) if brut else (r.status, json.loads(t) if t else None)
    except urllib.error.HTTPError as e:
        t = e.read().decode()
        try: return e.code, json.loads(t)
        except Exception: return e.code, t


def check(nom, cond, info=None):
    global ok, ko
    if cond:
        ok += 1; print('OK  ', nom)
    else:
        ko += 1; print('FAIL', nom, '->', str(info)[:400])


def photo_png(l, h):
    """Photo d'identité de test (format 4:5) : visage clair sur fond bleu, sans bibliothèque externe."""
    lignes = b''
    for y in range(h):
        lignes += b'\x00'
        for x in range(l):
            if (x - l / 2) ** 2 + (y - h * 0.35) ** 2 < (l * 0.2) ** 2:
                lignes += bytes((240, 205, 170))
            elif y > h * 0.6 and abs(x - l / 2) < l * 0.35:
                lignes += bytes((40, 60, 110))
            else:
                lignes += bytes((120, 160, 210))
    bloc = lambda t, d: len(d).to_bytes(4, 'big') + t + d + zlib.crc32(t + d).to_bytes(4, 'big')
    return (b'\x89PNG\r\n\x1a\n' + bloc(b'IHDR', l.to_bytes(4, 'big') + h.to_bytes(4, 'big') + bytes((8, 2, 0, 0, 0)))
            + bloc(b'IDAT', zlib.compress(lignes)) + bloc(b'IEND', b''))


def images_pdf(pdf):
    """Nombre d'images dans le PDF (objets /Subtype /Image)."""
    return len(re.findall(rb'/Subtype\s*/Image', pdf))


A = call('POST', '/auth/login', {'email': ADMIN_EMAIL, 'motDePasse': ADMIN_MDP})[1]['token']
annee = call('GET', '/annees/courante', token=A)[1]['libelle']
q = lambda **kw: urllib.parse.urlencode(kw)

# classe la plus fournie en matières, et un élève qui a des notes
mats = call('GET', '/matieres', token=A)[1]
par_classe = {}
for m in mats:
    for a in m['classes'] or []:
        par_classe.setdefault(a['classeId'], []).append(m)
classe = max(par_classe, key=lambda c: len(par_classe[c]))
matieres = sorted(par_classe[classe], key=lambda m: m['nom'])
check(f'classe {classe} : au moins 7 matières', len(matieres) >= 7, len(matieres))
eleve = None
for el in call('GET', f'/classes/{classe}/eleves', token=A)[1]:
    s, b = call('GET', '/bulletins?' + q(eleveId=el['id'], trimestre='Trimestre 1', anneeScolaire=annee), token=A)
    if s == 200 and sum(1 for m in b['matieres'] if m['note'] is not None) >= 7:
        eleve = el; break
check('élève avec des notes', eleve is not None)

origine_groupes = {m['id']: m.get('groupe') or 'COMPLEMENTAIRE' for m in matieres}
s, ph = call('GET', f"/eleves/{eleve['id']}/photo", token=A)
origine_photo = ph.get('image') if s == 200 and isinstance(ph, dict) else None

try:
    # ------------------------------------------------------------ un groupe différent par matière notée
    notees = [m['matiere'] for m in b['matieres'] if m['note'] is not None]
    choix = {}
    for i, m in enumerate([m for m in matieres if m['nom'] in notees][:7]):
        g = GROUPES[i]
        s, r = call('PUT', f"/matieres/{m['id']}", {'nom': m['nom'], 'groupe': g}, A)
        check(f'« {m["nom"]} » → {g}', s == 200 and r['groupe'] == g, (s, r))
        choix[m['nom']] = g

    s, b = call('GET', '/bulletins?' + q(eleveId=eleve['id'], trimestre='Trimestre 1', anneeScolaire=annee), token=A)
    ordre = [g['groupe'] for g in b['groupes']]
    check('bulletin général : les 7 groupes, dans l\'ordre', ordre == [g for g in GROUPES if g in choix.values()], ordre)
    check('bulletin général : libellés', all(g['libelle'] == LIBELLES[g['groupe']] for g in b['groupes']), [g['libelle'] for g in b['groupes']])
    lignes = {m['matiere']: m['groupe'] for m in b['matieres']}
    check('chaque matière dans son groupe', all(lignes.get(n) == g for n, g in choix.items()), lignes)
    tech = {g['groupe']: g['totalCoefficients'] for g in b['groupesTechniques']}
    attendu = {}
    for m in b['matieres']:
        if m['note'] is not None:
            attendu[TECH[m['groupe']]] = attendu.get(TECH[m['groupe']], 0) + m['coefficient']
    check('bulletin technique : général / professionnel / divers', tech == attendu, (tech, attendu))
    check('technique : TECHNIQUE et PROFESSIONNEL dans « enseignement professionnel »',
          set(tech) == {'GENERAL', 'PROFESSIONNEL', 'DIVERS'}, tech)

    # ------------------------------------------------------------ photo sur les deux modèles
    png = 'data:image/png;base64,' + base64.b64encode(photo_png(120, 150)).decode()
    s, r = call('PUT', f"/eleves/{eleve['id']}/photo", {'image': png}, A)
    check('photo enregistrée', s == 200 and r['aPhoto'], (s, r))
    req = {'eleveId': eleve['id'], 'trimestre': 'Trimestre 1', 'anneeScolaire': annee, 'decision': ''}
    for modele in ('GENERAL', 'TECHNIQUE'):
        s, pdf = call('POST', '/bulletins/generer-pdf', dict(req, modele=modele), A, brut=True)
        check(f'PDF {modele} produit', s == 200 and pdf[:4] == b'%PDF', s)
        open(os.path.join(SORTIE, f'groupes_{modele.lower()}.pdf'), 'wb').write(pdf)
        avec = images_pdf(pdf)
        call('DELETE', f"/eleves/{eleve['id']}/photo", token=A)
        s, pdf2 = call('POST', '/bulletins/generer-pdf', dict(req, modele=modele), A, brut=True)
        open(os.path.join(SORTIE, f'groupes_{modele.lower()}_sans_photo.pdf'), 'wb').write(pdf2)
        check(f'PDF {modele} : la photo est bien dans le bulletin', avec == images_pdf(pdf2) + 1, (avec, images_pdf(pdf2)))
        call('PUT', f"/eleves/{eleve['id']}/photo", {'image': png}, A)
    # en lot (une classe entière) : la photo est aussi présente
    import io, zipfile
    s, z = call('GET', f'/bulletins/classe/{classe}/pdf-lot?' + q(trimestre='Trimestre 1', anneeScolaire=annee, modele='TECHNIQUE'), token=A, brut=True)
    zf = zipfile.ZipFile(io.BytesIO(z)) if s == 200 else None
    nom = next((n for n in zf.namelist() if eleve['nom'].upper() in n.upper()), None) if zf else None
    check('bulletins en lot : photo présente', nom and images_pdf(zf.read(nom)) >= images_pdf(pdf2) + 1, (s, nom))
finally:
    for m in matieres:
        call('PUT', f"/matieres/{m['id']}", {'nom': m['nom'], 'groupe': origine_groupes[m['id']]}, A)
    if origine_photo:
        call('PUT', f"/eleves/{eleve['id']}/photo", {'image': origine_photo}, A)
    else:
        call('DELETE', f"/eleves/{eleve['id']}/photo", token=A)

print(f'\n{ok} OK, {ko} FAIL')
sys.exit(1 if ko else 0)
