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
        corps = self._corps()
        if self.path == "/api/qrcode/acces/verifier":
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
            self.reservations.add((corps["usagerId"], corps["salleId"]))
            return self._repondre(201, corps)
        self._repondre(404)


class ScannerTest(unittest.TestCase):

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
