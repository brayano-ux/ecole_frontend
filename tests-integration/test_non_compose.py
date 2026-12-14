"""Matière non composée par un élève : affichée avec « / », 0 point, coefficient compté ;
bandeau « RAPPEL DES MOYENNES » (moyenne et rang en grand) sur les deux modèles.
Base de TEST MySQL : les notes retirées pour l'essai sont remises à la fin."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from commun import SORTIE, ADMIN_EMAIL, ADMIN_MDP, URL_MYSQL
import json, urllib.error, urllib.parse, urllib.request

BASE = URL_MYSQL
ok = ko = 0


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


A = call('POST', '/auth/login', {'email': ADMIN_EMAIL, 'motDePasse': ADMIN_MDP})[1]['token']
annee = call('GET', '/annees/courante', token=A)[1]['libelle']
q = lambda **kw: urllib.parse.urlencode(kw)
bulletin = lambda el, p: call('GET', '/bulletins?' + q(eleveId=el, trimestre=p, anneeScolaire=annee), token=A)[1]

# un élève avec au moins 3 matières notées en Séquence 1
toutes = call('GET', '/notes', token=A)[1]
par_eleve = {}
for n in toutes:
    if n['sequence'] == 'Séquence 1' and n['anneeScolaire'] == annee:
        par_eleve.setdefault(n['eleveId'], []).append(n)
eleve = next(e for e, ns in sorted(par_eleve.items()) if len({n['matiereId'] for n in ns}) >= 3)
avant = bulletin(eleve, 'Séquence 1')
cible = next(m for m in avant['matieres'] if m['note'] is not None)
retirees = [n for n in par_eleve[eleve] if n['matiereNom'] == cible['matiere']]
check('élève et matière choisis', retirees, cible['matiere'])

try:
    for n in retirees:
        call('DELETE', f"/notes/{n['id']}", token=A)
    b = bulletin(eleve, 'Séquence 1')
    ligne = next((m for m in b['matieres'] if m['matiere'] == cible['matiere']), None)
    check('la matière non composée reste sur le bulletin', ligne is not None, [m['matiere'] for m in b['matieres']])
    check('« / » à la place de la note (note vide, mention « Non composé »)',
          ligne and ligne['note'] is None and ligne['appreciation'] == 'Non composé', ligne)
    check('0 point pour cette matière', ligne and ligne['total'] == 0, ligne)
    check('son coefficient est compté dans le total', b['totalCoefficients'] == avant['totalCoefficients'],
          (b['totalCoefficients'], avant['totalCoefficients']))
    check('total des points diminué de sa note × coefficient',
          abs(b['totalPoints'] - (avant['totalPoints'] - cible['total'])) < 0.02, (b['totalPoints'], avant['totalPoints'], cible['total']))
    check('moyenne = points / coefficients (coefficient compté)',
          abs(b['moyenneGenerale'] - b['totalPoints'] / b['totalCoefficients']) < 0.01, (b['moyenneGenerale'], b['totalPoints'], b['totalCoefficients']))
    check('toujours classé(e)', b['rang'] is not None, b['rang'])

    # trimestre : la séquence manquante compte pour 0 dans la moyenne de la matière
    t = bulletin(eleve, 'Trimestre 1')
    lt = next((m for m in t['matieres'] if m['matiere'] == cible['matiere']), None)
    if lt and lt['notesSequences'][1] is not None:
        check('trimestre : « / » en Séq. 1, moyenne = Séq. 2 ÷ 2',
              lt['notesSequences'][0] is None and abs(lt['note'] - lt['notesSequences'][1] / 2) < 0.02, lt)
    else:
        check('trimestre : matière « / », coefficient compté', lt and lt['note'] is None and lt['total'] == 0, lt)

    req = {'eleveId': eleve, 'trimestre': 'Trimestre 1', 'anneeScolaire': annee, 'decision': ''}
    for modele in ('GENERAL', 'TECHNIQUE'):
        for periode in ('Séquence 1', 'Trimestre 1'):
            s, pdf = call('POST', '/bulletins/generer-pdf', dict(req, trimestre=periode, modele=modele), A, brut=True)
            check(f'PDF {modele} {periode}', s == 200 and pdf[:4] == b'%PDF', s)
            nom = f"non_compose_{modele.lower()}_{'seq' if periode.startswith('S') else 'trim'}.pdf"
            open(os.path.join(SORTIE, nom), 'wb').write(pdf)
finally:
    for n in retirees:
        call('POST', '/notes', {'eleveId': n['eleveId'], 'matiereId': n['matiereId'], 'valeur': n['valeur'],
                                'sequence': n['sequence'], 'anneeScolaire': n['anneeScolaire']}, A)

apres = bulletin(eleve, 'Séquence 1')
check('notes remises : bulletin identique au départ', abs(apres['moyenneGenerale'] - avant['moyenneGenerale']) < 0.005,
      (apres['moyenneGenerale'], avant['moyenneGenerale']))
print(f'\n{ok} OK, {ko} FAIL')
sys.exit(1 if ko else 0)
