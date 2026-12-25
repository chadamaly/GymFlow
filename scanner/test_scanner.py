"""Tests of the scanner simulator against a fake GymFlow (standard library only).

    python -m unittest -v        (from the scanner/ folder)
"""
import base64
import io
import json
import threading
import unittest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

import scanner


def faux_jwt(sub: str) -> str:
    def b64(d: dict) -> str:
        return base64.urlsafe_b64encode(json.dumps(d).encode()).decode().rstrip("=")
    return f"{b64({'alg': 'none'})}.{b64({'sub': sub})}.signature"


class FauxGymflow(BaseHTTPRequestHandler):
    """Minimal imitation of the 3 services behind Kong, with the real decision rules."""
    jetons: dict = {}          # jeton -> usager
    abonnes: set = set()
    reservations: set = set()  # (usager, salle)
    exiger_borne = False       # qrcode with gymflow.borne.authentification=true
    demandes_jeton_borne = 0   # calls to the Keycloak token endpoint

    def log_message(self, *args):
        pass

    def _repondre(self, statut: int, corps=None):
        donnees = json.dumps(corps).encode() if corps is not None else b""
        self.send_response(statut)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(donnees)))
        self.end_headers()
        self.wfile.write(donnees)

    def _corps(self) -> dict:
        return json.loads(self.rfile.read(int(self.headers.get("Content-Length", 0))) or b"{}")

    def _usager(self):
        auth = self.headers.get("Authorization", "")
        return scanner.sub_du_jwt(auth[7:]) if auth.startswith("Bearer ") else None

    def do_GET(self):
        if self.path == "/api/qrcode/acces/qr":
            usager = self._usager()
            if not usager:
                return self._repondre(401)
            jeton = f"jeton-{len(self.jetons)}"
            self.jetons[jeton] = usager
            png = base64.b64encode(b"\x89PNG fausse image").decode()
            return self._repondre(200, {"jeton": jeton, "expireLe": "2026-12-21T10:01:00Z", "qrPngBase64": png})
        self._repondre(404)

    def do_POST(self):
        if self.path == "/auth/realms/gymflow/protocol/openid-connect/token":
            from urllib.parse import parse_qs
            form = parse_qs(self.rfile.read(int(self.headers["Content-Length"])).decode())
            FauxGymflow.demandes_jeton_borne += 1
            if form.get("grant_type") != ["client_credentials"] or form.get("client_secret") != ["bon-secret"]:
                return self._repondre(401, {"error": "unauthorized_client"})
            return self._repondre(200, {"access_token": faux_jwt("service-account-" + form["client_id"][0]),
                                        "expires_in": 300})
        corps = self._corps()
        if self.path == "/api/qrcode/acces/verifier":
            if self.exiger_borne and not (self._usager() or "").startswith("service-account-"):
                return self._repondre(401)
            usager = self.jetons.get(corps["jeton"])
            if usager is None:
                return self._repondre(200, {"decision": "REFUSE", "motif": "QR_EXPIRED"})
            if usager not in self.abonnes:
                return self._repondre(200, {"decision": "REFUSE", "motif": "SUBSCRIPTION_INACTIVE"})
            if (usager, corps["salleId"]) not in self.reservations:
                return self._repondre(200, {"decision": "REFUSE", "motif": "NO_BOOKING"})
            del self.jetons[corps["jeton"]]   # single use
            return self._repondre(200, {"decision": "AUTORISE", "motif": "OK"})
        if self.path == "/api/souscription/abonnements":
            usager = self._usager()
            if not usager:
                return self._repondre(401)
            self.abonnes.add(usager)
            return self._repondre(201, {"usagerId": usager, "statut": "ACTIF"})
        if self.path == "/api/reservation/reservations/provisoires":
            if not self._usager():   # Kong: JWT required on /api/reservation
                return self._repondre(401)
            self.reservations.add((corps["usagerId"], corps["salleId"]))
            return self._repondre(201, corps)
        self._repondre(404)


class AvecFauxGymflow(unittest.TestCase):
    """Starts the fake GymFlow once per test class and resets its state before each test."""

    @classmethod
    def setUpClass(cls):
        cls.serveur = ThreadingHTTPServer(("127.0.0.1", 0), FauxGymflow)
        threading.Thread(target=cls.serveur.serve_forever, daemon=True).start()
        cls.url = f"http://127.0.0.1:{cls.serveur.server_address[1]}"
        cls.services = scanner.Services.depuis_passerelle(cls.url, insecure=False)

    @classmethod
    def tearDownClass(cls):
        cls.serveur.shutdown()

    def setUp(self):
        FauxGymflow.jetons, FauxGymflow.abonnes, FauxGymflow.reservations = {}, set(), set()
        FauxGymflow.exiger_borne, FauxGymflow.demandes_jeton_borne = False, 0


class ScannerTest(AvecFauxGymflow):

    def test_sub_du_jwt(self):
        self.assertEqual(scanner.sub_du_jwt(faux_jwt("abc-123")), "abc-123")
        with self.assertRaises(ValueError):
            scanner.sub_du_jwt("pas-un-jwt")

    def test_urls_derriere_kong(self):
        s = scanner.Services.depuis_passerelle("https://10.0.0.1/", insecure=True)
        self.assertEqual(s.qrcode, "https://10.0.0.1/api/qrcode")
        self.assertEqual(s.reservation, "https://10.0.0.1/api/reservation")
        self.assertIsNotNone(s.contexte_ssl)

    def test_jeton_inconnu_refuse_code_1(self):
        sortie = io.StringIO()
        code = scanner.scanner_une_fois(self.services, "inconnu", "salle-1", sortie)
        self.assertEqual(code, scanner.CODE_REFUSE)
        self.assertIn("ACCES REFUSE", sortie.getvalue())
        self.assertIn("QR_EXPIRED", sortie.getvalue())

    def test_autorise_code_0(self):
        FauxGymflow.jetons["j"] = "u-1"
        FauxGymflow.abonnes.add("u-1")
        FauxGymflow.reservations.add(("u-1", "salle-1"))
        sortie = io.StringIO()
        self.assertEqual(scanner.scanner_une_fois(self.services, "j", "salle-1", sortie), scanner.CODE_AUTORISE)
        self.assertIn("PORTE OUVERTE", sortie.getvalue())

    def test_service_injoignable_code_2(self):
        absent = scanner.Services.depuis_passerelle("http://127.0.0.1:9", insecure=False)
        sortie = io.StringIO()
        self.assertEqual(scanner.scanner_une_fois(absent, "j", "salle-1", sortie), scanner.CODE_ERREUR)
        self.assertIn("injoignable", sortie.getvalue())

    def test_scenario_complet(self):
        code = scanner.main(["--url", self.url, "scenario", "--token", faux_jwt("u-demo"), "--salle", "salle-1"])
        self.assertEqual(code, 0)

    def test_telephone_enregistre_l_image(self):
        import tempfile, os
        with tempfile.TemporaryDirectory() as dossier:
            chemin = os.path.join(dossier, "qr.png")
            code = scanner.main(["--url", self.url, "telephone", "--token", faux_jwt("u-2"), "--sortie", chemin])
            self.assertEqual(code, 0)
            with open(chemin, "rb") as f:
                self.assertTrue(f.read().startswith(b"\x89PNG"))

    def test_charge(self):
        self.assertEqual(scanner.main(["--url", self.url, "charge", "--requetes", "20", "--paralleles", "4"]), 0)


if __name__ == "__main__":
    unittest.main()


class AuthBorneTest(AvecFauxGymflow):
    """The scanner authenticates itself to Keycloak (client credentials) when qrcode requires it."""

    def borne(self, secret: str) -> "scanner.Services":
        services = scanner.Services.depuis_passerelle(self.url, insecure=False)
        services.auth_borne = scanner.AuthBorne(f"{self.url}/auth/realms/gymflow", "borne", secret)
        return services

    def test_borne_authentifiee_jeton_demande_une_seule_fois(self):
        FauxGymflow.exiger_borne = True
        services, sortie = self.borne("bon-secret"), io.StringIO()
        self.assertEqual(scanner.scanner_une_fois(services, "inconnu", "salle-1", sortie), scanner.CODE_REFUSE)
        self.assertEqual(scanner.scanner_une_fois(services, "inconnu", "salle-1", sortie), scanner.CODE_REFUSE)
        self.assertEqual(FauxGymflow.demandes_jeton_borne, 1)   # cached until shortly before expiry

    def test_borne_sans_jeton_refusee_par_qrcode(self):
        FauxGymflow.exiger_borne = True
        sortie = io.StringIO()
        self.assertEqual(scanner.scanner_une_fois(self.services, "j", "salle-1", sortie), scanner.CODE_ERREUR)
        self.assertIn("BORNE NON AUTHENTIFIEE", sortie.getvalue())
        self.assertIn("--borne-client", sortie.getvalue())

    def test_mauvais_secret_refuse_par_keycloak(self):
        sortie = io.StringIO()
        self.assertEqual(scanner.scanner_une_fois(self.borne("faux"), "j", "salle-1", sortie), scanner.CODE_ERREUR)
        self.assertIn("Keycloak refuse la borne", sortie.getvalue())

    def test_client_sans_secret_dans_l_environnement(self):
        import os
        from unittest import mock
        with mock.patch.dict(os.environ, {"GYMFLOW_BORNE_SECRET": ""}):
            code = scanner.main(["--url", self.url, "--borne-client", "borne",
                                 "verifier", "--salle", "s", "--jeton", "j"])
        self.assertEqual(code, scanner.CODE_ERREUR)

    def test_secret_lu_dans_l_environnement(self):
        import os
        from unittest import mock
        FauxGymflow.exiger_borne = True
        with mock.patch.dict(os.environ, {"GYMFLOW_BORNE_SECRET": "bon-secret"}):
            code = scanner.main(["--url", self.url, "--borne-client", "borne",
                                 "verifier", "--salle", "s", "--jeton", "inconnu"])
        self.assertEqual(code, scanner.CODE_REFUSE)

    def test_messages_d_erreur_explicites(self):
        cas = {403: "BORNE NON AUTORISEE", 429: "TROP DE REQUETES",
               503: "PANNE DU CONTROLE D'ACCES", None: "SERVICE INJOIGNABLE"}
        for statut, titre in cas.items():
            sortie = io.StringIO()
            code = scanner.afficher_erreur(scanner.ErreurHttp(statut, "detail"), sortie)
            self.assertEqual(code, scanner.CODE_ERREUR)
            self.assertIn(titre, sortie.getvalue())
            self.assertIn("porte fermée", sortie.getvalue())

    def test_jeton_de_borne_rejete_par_la_passerelle(self):
        sortie = io.StringIO()
        erreur = scanner.ErreurHttp(401, "HTTP 401 : No credentials found for given 'iss'")
        scanner.afficher_erreur(erreur, sortie, avec_jeton_borne=True)
        self.assertIn("JETON DE LA BORNE REJETE", sortie.getvalue())
        self.assertIn("No credentials found", sortie.getvalue())

