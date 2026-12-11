"""Réglages communs des tests d'intégration (voir LISEZMOI.md).

Les tests parlent à l'application démarrée (API HTTP), jamais à la vraie base de l'école.
"""
import os

ICI = os.path.dirname(os.path.abspath(__file__))
PROJET = os.path.dirname(ICI)                      # gestion/
RACINE = os.path.dirname(PROJET)                   # gestionnaire/
SORTIE = os.environ.get('TESTS_SORTIE') or os.path.join(ICI, 'sortie')   # PDF, bases jetables, journaux
os.makedirs(SORTIE, exist_ok=True)

JAVA = os.path.join(os.environ['JAVA_HOME'], 'bin', 'java.exe') if os.environ.get('JAVA_HOME') else 'java'
JAR = os.path.join(PROJET, 'target', 'gestion-0.0.1-SNAPSHOT.jar')
WEB = os.path.join(RACINE, 'frontend', 'dist', 'frontend', 'browser')

# Serveur de test MySQL (base gestion_ecole_test, port 8081) et serveur « bureau » jetable (base H2, port 8082)
URL_MYSQL = os.environ.get('TEST_URL_MYSQL', 'http://localhost:8081/api')
URL_BUREAU = os.environ.get('TEST_URL_BUREAU', 'http://127.0.0.1:8082/api')

# Compte administrateur de la base de TEST MySQL : à fournir par variables d'environnement
ADMIN_EMAIL = os.environ.get('TEST_ADMIN_EMAIL', 'admin@ecole.local')
ADMIN_MDP = os.environ.get('TEST_ADMIN_MDP', '')
