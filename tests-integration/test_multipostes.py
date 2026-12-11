"""Essais de la version multi-postes : serveur, recherche par les postes, reprise de la base « un poste »,
première configuration réservée au PC serveur, limite des connexions, arrêt propre."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from commun import SORTIE, ADMIN_EMAIL, ADMIN_MDP, URL_MYSQL, URL_BUREAU, JAVA, JAR, WEB, PROJET
import json, os, shutil, socket, subprocess, sys, time, urllib.error, urllib.request

ICI = os.path.dirname(os.path.abspath(__file__))
MP = os.path.join(SORTIE, 'multipostes')
ok = ko = 0
processus = []


def check(nom, cond, info=None):
    global ok, ko
    if cond:
        ok += 1; print('OK  ', nom)
    else:
        ko += 1; print('FAIL', nom, '->', str(info)[:300])


def call(base, method, path, body=None, token=None):
    req = urllib.request.Request(base + path, method=method, data=json.dumps(body).encode() if body is not None else None)
    req.add_header('Content-Type', 'application/json')
    if token: req.add_header('Authorization', 'Bearer ' + token)
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            t = r.read(); return r.status, (json.loads(t) if t else None)
    except urllib.error.HTTPError as e:
        t = e.read().decode()
        try: return e.code, json.loads(t)
        except Exception: return e.code, t
    except Exception as e:
        return 0, str(e)


def ip_locale():
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        s.connect(('10.255.255.255', 1)); return s.getsockname()[0]
    except Exception:
        return None
    finally:
        s.close()


def serveur(dossier, port):
    journal = open(os.path.join(MP, f'serveur-{port}.out'), 'a')
    p = subprocess.Popen([JAVA, f'-Dapp.donnees={dossier}', f'-Dapp.port={port}', f'-Dapp.frontend.dir={WEB}',
                          '-jar', JAR, '--serveur'], stdout=journal, stderr=subprocess.STDOUT)
    processus.append(p)
    for _ in range(90):
        if p.poll() is not None: return p
        if call(f'http://127.0.0.1:{port}', 'GET', '/api/installation')[0] == 200: return p
        time.sleep(2)
    return p


def poste(port, *options, appdata=None):
    env = dict(os.environ, APPDATA=appdata or os.path.join(MP, 'appdata'))
    r = subprocess.run([JAVA, f'-Dapp.port={port}', *options, '-jar', JAR, '--trouver-serveur'],
                       capture_output=True, text=True, env=env, timeout=120)
    return r.returncode, r.stdout.strip()


# Petite image PNG (1 pixel) pour la photo d'élève
PNG = 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=='


def preparer_ancienne_base(dossier):
    """Fabrique une base de la version « un poste » (1.1.0) : établissement, compte, élève avec photo, sauvegarde."""
    journal = open(os.path.join(MP, 'ancien-poste.out'), 'a')
    p = subprocess.Popen([JAVA, f'-Dapp.donnees={dossier}', '-Dapp.jwt.secret=' + 'x' * 48, f'-Dapp.frontend.dir={WEB}',
                          '-jar', JAR, '--spring.profiles.active=bureau', '--server.port=18099'],
                         stdout=journal, stderr=subprocess.STDOUT)
    B = 'http://127.0.0.1:18099'
    try:
        for _ in range(90):
            if call(B, 'GET', '/api/installation')[0] == 200: break
            time.sleep(2)
        s, r = call(B, 'POST', '/api/installation', {'nomEtablissement': 'Collège Un Poste', 'nom': 'Directeur',
                                                    'email': 'dir@test.cm', 'motDePasse': 'MotDePasse2026'})
        assert s == 200, ('installation de l ancienne base', s, r)
        T = r['token']
        s, e = call(B, 'POST', '/api/eleves', {'nom': 'PHOTO', 'prenom': 'Ancien', 'sexe': 'F', 'dateNaissance': '2012-05-06',
                                              'lieuNaissance': 'Yaoundé', 'nomParent': 'P', 'telephoneParent': '6',
                                              'matricule': 'ANC-01'}, T)
        assert s == 200, ('élève de l ancienne base', s, e)
        s, r = call(B, 'PUT', f"/api/eleves/{e['id']}/photo", {'image': PNG}, T)
        assert s == 200, ('photo', s, r)
        s, r = call(B, 'POST', '/api/sauvegardes', {}, T)
        assert s == 200, ('sauvegarde', s, r)
        time.sleep(3)  # la base H2 écrit ses dernières modifications sur le disque (environ 1 s)
    finally:
        p.terminate()
        p.wait(timeout=30)
        journal.close()


def debloquer(dossier, email='', attente=30):
    """Demande de secours comme le raccourci « Débloquer le compte administrateur »."""
    resultat = os.path.join(dossier, 'securite', 'reinitialisation-admin.txt')
    if os.path.exists(resultat): os.remove(resultat)
    with open(os.path.join(dossier, 'reinitialiser-admin'), 'w', encoding='utf-8') as f: f.write(email)
    fin = time.time() + attente
    while not os.path.exists(resultat) and time.time() < fin: time.sleep(0.5)
    if not os.path.exists(resultat): return None
    valeurs = dict(l.split('=', 1) for l in open(resultat, encoding='utf-8').read().splitlines() if '=' in l)
    os.remove(resultat)
    return valeurs


try:
    if os.path.exists(MP): shutil.rmtree(MP)
    os.makedirs(os.path.join(MP, 'appdata'))
    ancien = os.path.join(MP, 'ancien-poste')
    preparer_ancienne_base(ancien)
    srv1, srv2 = os.path.join(MP, 'serveur1'), os.path.join(MP, 'serveur2')
    os.makedirs(srv1); os.makedirs(srv2)
    # comme l'installateur : UTF-8 avec BOM
    with open(os.path.join(srv1, 'ancienne-base.txt'), 'w', encoding='utf-8-sig') as f: f.write(ancien + '\r\n')

    IP = ip_locale()
    print('IP locale :', IP)
    L1, L2 = 'http://127.0.0.1:18090', 'http://127.0.0.1:18092'
    R1 = f'http://{IP}:18090' if IP else None
    R2 = f'http://{IP}:18092' if IP else None

    # ------------------------------------------------------------ serveur 1 : reprise de la base « un poste »
    p1 = serveur(srv1, 18090)
    s, etat = call(L1, 'GET', '/api/installation')
    check('serveur 1 démarré', s == 200, (s, etat))
    check('mode serveur annoncé', s == 200 and etat['modeServeur'] and etat['modeBureau'], etat)
    check('base « un poste » reprise (déjà configurée)', s == 200 and etat['aInstaller'] is False, etat)
    check('indication de reprise marquée faite', os.path.exists(os.path.join(srv1, 'ancienne-base.reprise.txt')))
    check('ancienne base laissée en place', os.path.exists(os.path.join(ancien, 'base', 'ecole.mv.db')))
    check('sauvegardes reprises', len(os.listdir(os.path.join(srv1, 'sauvegardes'))) >= 1)
    s, r = call(L1, 'POST', '/api/auth/login', {'email': 'dir@test.cm', 'motDePasse': 'MotDePasse2026'})
    check('connexion avec le compte de l\'ancienne base', s == 200, (s, r))
    T1 = r['token'] if s == 200 else None
    s, eleves = call(L1, 'GET', '/api/eleves', token=T1)
    check('élèves de l\'ancienne base présents', s == 200 and any(e['nom'] == 'PHOTO' and e['aPhoto'] for e in eleves), eleves)

    # second lancement sur les mêmes données : refusé
    second = subprocess.run([JAVA, f'-Dapp.donnees={srv1}', '-Dapp.port=18094', '-jar', JAR, '--serveur'],
                            capture_output=True, text=True, timeout=60)
    check('un seul serveur par dossier de données', 'tourne déjà' in (second.stdout + second.stderr), second.stderr[-300:])

    # ------------------------------------------------------------ accès depuis le réseau
    if R1:
        s, r = call(R1, 'GET', '/api/installation')
        check('serveur joignable par l\'adresse réseau', s == 200, (s, r))
        s, r = call(R1, 'POST', '/api/auth/login', {'email': 'dir@test.cm', 'motDePasse': 'MotDePasse2026'})
        TR = r['token'] if s == 200 else None
        s, cree = call(R1, 'POST', '/api/eleves', {'nom': 'RESEAU', 'prenom': 'Poste', 'sexe': 'M', 'dateNaissance': '2011-02-03',
                                                  'lieuNaissance': 'Douala', 'nomParent': 'P', 'telephoneParent': '6', 'matricule': 'RES-01'}, TR)
        s2, eleves = call(L1, 'GET', '/api/eleves', token=T1)
        check('donnée saisie sur un poste visible sur un autre', s == 200 and any(e['matricule'] == 'RES-01' for e in eleves), (s, cree))

    # ------------------------------------------------------------ recherche du serveur
    reponses = []
    u = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    u.setsockopt(socket.SOL_SOCKET, socket.SO_BROADCAST, 1)
    u.settimeout(2)
    u.sendto(b'ECOLE-NUMERIQUE?1', ('255.255.255.255', 18091))
    try:
        while True:
            data, adr = u.recvfrom(512); reponses.append((data.decode('utf-8'), adr[0]))
    except socket.timeout:
        pass
    u.sendto(b'autre chose', ('127.0.0.1', 18091))
    try:
        u.recvfrom(512); muet = False
    except socket.timeout:
        muet = True
    u.close()
    check('réponse à la diffusion', any(r.startswith('ECOLE-NUMERIQUE!1;18090;') for r, _ in reponses), reponses)
    check('silence sur une question inconnue', muet)

    code, sortie = poste(18090)
    check('poste : serveur trouvé sur ce PC', code == 0 and ':18090/' in sortie, (code, sortie))
    code, sortie = poste(18090, '-Dapp.poste.reseauSeul=true')
    check('poste : serveur trouvé par recherche réseau', code == 0 and ':18090/' in sortie and '127.0.0.1' not in sortie, (code, sortie))
    memo = os.path.join(MP, 'appdata2', 'EcoleNumerique')
    os.makedirs(memo)
    with open(os.path.join(memo, 'serveur.txt'), 'w') as f: f.write('http://10.254.254.254:18090/')
    t0 = time.time()
    code, sortie = poste(18090, appdata=os.path.join(MP, 'appdata2'))
    check(f'poste : serveur mémorisé injoignable, autre trouvé ({time.time() - t0:.0f} s)', code == 0 and ':18090/' in sortie, (code, sortie))
    code, sortie = poste(18098, '-Dapp.poste.reseauSeul=true')
    check('poste : aucun serveur → « AUCUN »', code == 2 and sortie == 'AUCUN', (code, sortie))

    # ------------------------------------------------------------ serveur 2 : première configuration
    p2 = serveur(srv2, 18092)
    s, etat = call(L2, 'GET', '/api/installation')
    check('serveur neuf : à configurer, depuis ce PC', s == 200 and etat['aInstaller'] and etat['installationIci'], etat)
    conf = {'nomEtablissement': 'Lycée Réseau', 'nom': 'Admin', 'email': 'admin@reseau.cm', 'motDePasse': 'MotDePasse2026'}
    if R2:
        s, etat = call(R2, 'GET', '/api/installation')
        check('serveur neuf : pas configurable depuis un autre poste', s == 200 and etat['aInstaller'] and not etat['installationIci'], etat)
        s, r = call(R2, 'POST', '/api/installation', conf)
        check('configuration refusée depuis le réseau', s == 403, (s, r))
    s, r = call(L2, 'POST', '/api/installation', conf)
    check('configuration acceptée sur le PC serveur', s == 200 and r.get('token'), (s, r))
    reponses = []
    u = socket.socket(socket.AF_INET, socket.SOCK_DGRAM); u.settimeout(2)
    u.sendto(b'ECOLE-NUMERIQUE?1', ('127.0.0.1', 18093))
    try: reponses.append(u.recvfrom(512)[0].decode('utf-8'))
    except socket.timeout: pass
    u.close()
    check('la recherche donne le nom de l\'établissement', reponses and reponses[0] == 'ECOLE-NUMERIQUE!1;18092;LYCÉE RÉSEAU', reponses)

    # ------------------------------------------------------------ limite des connexions
    statuts = [call(L2, 'POST', '/api/auth/login', {'email': 'admin@reseau.cm', 'motDePasse': 'mauvais'})[0] for _ in range(6)]
    check('5 échecs puis blocage (429)', statuts == [401] * 5 + [429], statuts)
    s, r = call(L2, 'POST', '/api/auth/login', {'email': 'admin@reseau.cm', 'motDePasse': 'MotDePasse2026'})
    check('bon mot de passe refusé pendant le blocage', s == 429 and 'minute' in str(r), (s, r))
    if R2:
        s, r = call(R2, 'POST', '/api/auth/login', {'email': 'admin@reseau.cm', 'motDePasse': 'MotDePasse2026'})
        check('les autres postes ne sont pas bloqués', s == 200, (s, r))

    # ------------------------------------------------------------ secours : débloquer le compte administrateur
    v = debloquer(srv2)
    check('déblocage : mot de passe provisoire donné au premier administrateur',
          v and v.get('email') == 'admin@reseau.cm' and len(v.get('motDePasse', '')) == 14, v)
    check('demande de déblocage effacée', not os.path.exists(os.path.join(srv2, 'reinitialiser-admin')))
    s, r = call(L2, 'POST', '/api/auth/login', {'email': 'admin@reseau.cm', 'motDePasse': v['motDePasse'] if v else ''})
    check('connexion avec le mot de passe provisoire (et blocage levé)', s == 200, (s, r))
    s, r = call(L2, 'POST', '/api/auth/login', {'email': 'admin@reseau.cm', 'motDePasse': 'MotDePasse2026'})
    check('ancien mot de passe refusé', s == 401, (s, r))
    v = debloquer(srv2, 'inconnu@reseau.cm')
    check('déblocage : compte inconnu signalé', v and 'Aucun compte' in v.get('erreur', ''), v)
    s, r = call(L1, 'POST', '/api/auth/login', {'email': 'dir@test.cm', 'motDePasse': 'MotDePasse2026'})
    T1 = r['token'] if s == 200 else None
    s, r = call(L1, 'POST', '/api/comptes', {'nom': 'Secrétaire', 'email': 'sec@test.cm', 'role': 'SECRETAIRE',
                                             'motDePasse': 'MotDePasse2026'}, T1)
    v = debloquer(srv1, 'sec@test.cm')
    check('déblocage : refusé pour un compte non administrateur', v and "n'est pas un compte administrateur" in v.get('erreur', ''), (s, r, v))
    # le script du raccourci, sans fenêtres
    script = os.path.join(PROJET, 'installateur', 'debloquer-admin.ps1')
    r = subprocess.run(['powershell.exe', '-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', script,
                        '-Donnees', srv2, '-Email', 'admin@reseau.cm', '-SansFenetre'],
                       capture_output=True, text=True, timeout=180)
    mdp = [l.split(':', 1)[1].strip() for l in r.stdout.splitlines() if 'provisoire' in l and ':' in l]
    s, rr = call(L2, 'POST', '/api/auth/login', {'email': 'admin@reseau.cm', 'motDePasse': mdp[0] if mdp else ''})
    check('raccourci « Débloquer » : mot de passe affiché et utilisable', r.returncode == 0 and s == 200, (r.stdout[-300:], r.stderr[-300:]))

    # ------------------------------------------------------------ arrêt propre puis redémarrage
    open(os.path.join(srv1, 'arreter'), 'w').close()
    try:
        p1.wait(timeout=60); arrete = True
    except subprocess.TimeoutExpired:
        arrete = False
    check('arrêt propre sur demande (fichier « arreter »)', arrete and p1.returncode == 0, p1.returncode)
    check('demande d\'arrêt effacée', not os.path.exists(os.path.join(srv1, 'arreter')))
    p1 = serveur(srv1, 18090)
    s, r = call(L1, 'POST', '/api/auth/login', {'email': 'dir@test.cm', 'motDePasse': 'MotDePasse2026'})
    s2, eleves = call(L1, 'GET', '/api/eleves', token=r['token'] if s == 200 else None)
    check('données intactes après redémarrage', s2 == 200 and any(e['matricule'] == 'RES-01' for e in eleves) if R1 else s2 == 200, s2)
finally:
    for p in processus:
        if p.poll() is None:
            p.terminate()
            try: p.wait(timeout=20)
            except subprocess.TimeoutExpired: p.kill()

print(f'\n{ok} OK, {ko} FAIL')
sys.exit(1 if ko else 0)
