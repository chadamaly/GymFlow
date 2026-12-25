#!/usr/bin/env python3
"""
GymFlow - entrance scanner simulator (use case 1).

The real scanner reads the QR code shown by the member's phone and asks the access control
whether the door may open:  POST /api/qrcode/acces/verifier {jeton, salleId}
                         -> {decision: AUTORISE|REFUSE, motif}

Standard library only. Optional: `pip install opencv-python` to read a QR code from a PNG image.

Examples (school network, self-signed certificate -> -k):
  python scanner.py -k borne --salle salle-1                      # interactive scanner
  python scanner.py -k verifier --salle salle-1 --jeton <JETON>   # one scan
  python scanner.py -k image --salle salle-1 qr.png               # scan a QR-code image
  python scanner.py -k telephone --token <JWT> --sortie qr.png    # the phone: get a QR code
  python scanner.py -k scenario --token <JWT> --salle salle-1     # full demo, end to end
  python scanner.py -k charge --requetes 600 --paralleles 20      # load for the HPA demo
Locally (services started with ./mvnw spring-boot:run): add --local.

Scanner authentication (when qrcode runs with gymflow.borne.authentification=true): the scanner
is a Keycloak confidential client (client credentials grant). Give its id with --borne-client
(or $GYMFLOW_BORNE_CLIENT) and its secret in $GYMFLOW_BORNE_SECRET (never on the command line):
  export GYMFLOW_BORNE_SECRET=...   ;  python scanner.py --local --borne-client borne borne --salle salle-1
"""
from __future__ import annotations

import argparse
import base64
import json
import os
import ssl
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
from pathlib import Path

URL_PAR_DEFAUT = os.environ.get("GYMFLOW_URL", "https://172.31.252.177")
DELAI_HTTP_S = 10

MOTIFS = {
    "OK": "abonnement actif et créneau réservé en cours",
    "QR_EXPIRED": "QR-code inconnu, expiré ou déjà utilisé : en générer un nouveau",
    "SUBSCRIPTION_INACTIVE": "pas d'abonnement actif",
    "NO_BOOKING": "pas de créneau réservé en cours dans cette salle",
    "SERVICE_INDISPONIBLE": "un service ne répond pas : accès refusé par sécurité",
}

# Exit codes of the "verifier" and "image" commands (usable from a script)
CODE_AUTORISE, CODE_REFUSE, CODE_ERREUR = 0, 1, 2


# ---------------------------------------------------------------- HTTP ---------

class ErreurHttp(Exception):
    def __init__(self, statut: int | None, message: str):
        super().__init__(message)
        self.statut = statut


class ErreurAuthBorne(ErreurHttp):
    """Keycloak did not give a token to the scanner (wrong secret, unknown client, unreachable)."""


class AuthBorne:
    """JWT of the scanner itself (Keycloak client credentials grant), cached until shortly before expiry."""
    MARGE_S = 30

    def __init__(self, url_realm: str, client_id: str, secret: str, contexte_ssl: ssl.SSLContext | None = None):
        self.url_jeton = f"{url_realm.rstrip('/')}/protocol/openid-connect/token"
        self.client_id, self.secret, self.contexte_ssl = client_id, secret, contexte_ssl
        self._jeton: str | None = None
        self._expire_a = 0.0

    def jeton(self) -> str:
        if self._jeton is None or time.monotonic() >= self._expire_a:
            donnees = urllib.parse.urlencode({"grant_type": "client_credentials",
                                              "client_id": self.client_id,
                                              "client_secret": self.secret}).encode()
            requete = urllib.request.Request(self.url_jeton, data=donnees, method="POST")
            try:
                with urllib.request.urlopen(requete, timeout=DELAI_HTTP_S, context=self.contexte_ssl) as r:
                    reponse = json.loads(r.read().decode())
            except urllib.error.HTTPError as e:
                raise ErreurAuthBorne(e.code, f"Keycloak refuse la borne '{self.client_id}' (HTTP {e.code}) : "
                                         f"{e.read().decode(errors='replace')[:200]}")
            except (urllib.error.URLError, TimeoutError, OSError) as e:
                raise ErreurAuthBorne(None, f"Keycloak injoignable ({self.url_jeton}) : {getattr(e, 'reason', e)}")
            self._jeton = reponse["access_token"]
            self._expire_a = time.monotonic() + max(0, int(reponse.get("expires_in", 60)) - self.MARGE_S)
        return self._jeton


@dataclass
class Services:
    """Base URL of each service (behind Kong: <gateway>/api/<service>)."""
    qrcode: str
    souscription: str
    reservation: str
    contexte_ssl: ssl.SSLContext | None = None
    auth_borne: AuthBorne | None = None   # None: scans sent without a token

    @staticmethod
    def depuis_passerelle(url: str, insecure: bool) -> "Services":
        url = url.rstrip("/")
        return Services(f"{url}/api/qrcode", f"{url}/api/souscription", f"{url}/api/reservation",
                        _contexte_ssl(insecure))

    @staticmethod
    def locaux() -> "Services":
        # ./mvnw spring-boot:run: qrcode on 8080, souscription on 8081, reservation on 8082
        return Services("http://localhost:8080", "http://localhost:8081", "http://localhost:8082")

    def appel(self, methode: str, url: str, corps: dict | None = None, jwt: str | None = None) -> dict | list | None:
        donnees = json.dumps(corps).encode() if corps is not None else None
        requete = urllib.request.Request(url, data=donnees, method=methode)
        requete.add_header("Accept", "application/json")
        if donnees is not None:
            requete.add_header("Content-Type", "application/json")
        if jwt:
            requete.add_header("Authorization", f"Bearer {jwt}")
        try:
            with urllib.request.urlopen(requete, timeout=DELAI_HTTP_S, context=self.contexte_ssl) as reponse:
                texte = reponse.read().decode()
                return json.loads(texte) if texte else None
        except urllib.error.HTTPError as e:
            raise ErreurHttp(e.code, f"HTTP {e.code} sur {methode} {url} : {e.read().decode(errors='replace')[:300]}")
        except (urllib.error.URLError, TimeoutError, OSError) as e:
            raise ErreurHttp(None, f"{url} injoignable : {getattr(e, 'reason', e)}")

    # -- use case 1 calls --

    def verifier(self, jeton: str, salle_id: str) -> dict:
        jwt_borne = self.auth_borne.jeton() if self.auth_borne else None
        return self.appel("POST", f"{self.qrcode}/acces/verifier", {"jeton": jeton, "salleId": salle_id},
                          jwt=jwt_borne)

    def generer_qr(self, jwt: str) -> dict:
        return self.appel("GET", f"{self.qrcode}/acces/qr", jwt=jwt)

    def creer_abonnement(self, jwt: str, formule: str = "DEMO", duree_jours: int = 30) -> dict:
        return self.appel("POST", f"{self.souscription}/abonnements",
                          {"formule": formule, "dureeJours": duree_jours}, jwt=jwt)

    def reserver_creneau(self, usager_id: str, salle_id: str, jwt: str | None = None) -> dict:
        # TEMPORARY endpoint of the reservation service (to be replaced by use case 2).
        # The member token is sent because Kong requires a JWT on /api/reservation.
        return self.appel("POST", f"{self.reservation}/reservations/provisoires",
                          {"usagerId": usager_id, "salleId": salle_id}, jwt=jwt)


def _contexte_ssl(insecure: bool) -> ssl.SSLContext | None:
    if not insecure:
        return None
    contexte = ssl.create_default_context()
    contexte.check_hostname = False
    contexte.verify_mode = ssl.CERT_NONE   # self-signed certificate of HAProxy (school network only)
    return contexte


# ------------------------------------------------------------- helpers ---------

def sub_du_jwt(jwt: str) -> str:
    """The "sub" claim of a JWT (read only, NOT verified: the services verify the signature)."""
    try:
        charge_utile = jwt.split(".")[1]
        charge_utile += "=" * (-len(charge_utile) % 4)
        return json.loads(base64.urlsafe_b64decode(charge_utile))["sub"]
    except (IndexError, ValueError, KeyError) as e:
        raise ValueError("jeton JWT illisible (sub introuvable)") from e


def lire_qr_image(chemin: Path) -> str:
    """Decodes the QR code of an image (needs opencv-python)."""
    try:
        import cv2  # optional dependency
    except ImportError as e:
        raise RuntimeError("lecture d'image impossible : pip install opencv-python") from e
    image = cv2.imread(str(chemin))
    if image is None:
        raise RuntimeError(f"image illisible : {chemin}")
    contenu, _, _ = cv2.QRCodeDetector().detectAndDecode(image)
    if not contenu:
        raise RuntimeError(f"aucun QR-code détecté dans {chemin}")
    return contenu


def afficher_decision(resultat: dict, sortie=sys.stdout) -> int:
    decision, motif = resultat.get("decision"), resultat.get("motif")
    explication = MOTIFS.get(motif, "")
    if decision == "AUTORISE":
        print("=" * 44, file=sortie)
        print("   PORTE OUVERTE  -  bienvenue !", file=sortie)
        print("=" * 44, file=sortie)
        return CODE_AUTORISE
    print("#" * 44, file=sortie)
    print(f"   ACCES REFUSE  ({motif})", file=sortie)
    print(f"   {explication}", file=sortie)
    print("#" * 44, file=sortie)
    return CODE_REFUSE


# HTTP errors of a scan, explained for the person in front of the scanner (title, what to do).
# 401/403 come from Kong or qrcode before any QR check: the scanner itself is rejected.
ERREURS_BORNE = {
    401: ("BORNE NON AUTHENTIFIEE",
          "la borne n'a pas de jeton Keycloak valide : lancer avec --borne-client <client> "
          "et le secret dans GYMFLOW_BORNE_SECRET"),
    403: ("BORNE NON AUTORISEE",
          "le compte utilisé n'a pas le rôle 'borne' (jeton d'usager ou client mal configuré)"),
    429: ("TROP DE REQUETES",
          "limite de débit de la passerelle atteinte : réessayer dans une minute"),
}


def afficher_erreur(e: ErreurHttp, sortie=sys.stdout, avec_jeton_borne: bool = False) -> int:
    if isinstance(e, ErreurAuthBorne):
        titre, conseil = "BORNE NON AUTHENTIFIEE", f"{e} (vérifier le client et GYMFLOW_BORNE_SECRET)"
    elif e.statut is None:
        titre, conseil = "SERVICE INJOIGNABLE", str(e)
    elif e.statut == 401 and avec_jeton_borne:
        # The scanner did get a Keycloak token: the gateway or qrcode rejected it
        titre, conseil = "JETON DE LA BORNE REJETE", f"refusé par la passerelle ou par qrcode : {e}"
    elif e.statut in ERREURS_BORNE:
        titre, conseil = ERREURS_BORNE[e.statut]
    elif e.statut >= 500:
        titre, conseil = "PANNE DU CONTROLE D'ACCES", f"HTTP {e.statut} : prévenir l'accueil"
    else:
        titre, conseil = f"ERREUR HTTP {e.statut}", str(e)
    print("!" * 44, file=sortie)
    print(f"   {titre}  -  porte fermée", file=sortie)
    print(f"   {conseil}", file=sortie)
    print("!" * 44, file=sortie)
    return CODE_ERREUR


def scanner_une_fois(services: Services, jeton: str, salle: str, sortie=sys.stdout) -> int:
    try:
        return afficher_decision(services.verifier(jeton, salle), sortie)
    except ErreurHttp as e:
        return afficher_erreur(e, sortie, avec_jeton_borne=services.auth_borne is not None)


# ------------------------------------------------------------- commands --------

def cmd_verifier(services: Services, args) -> int:
    return scanner_une_fois(services, args.jeton, args.salle)


def cmd_image(services: Services, args) -> int:
    try:
        jeton = lire_qr_image(Path(args.fichier))
    except RuntimeError as e:
        print(f"ERREUR : {e}")
        return CODE_ERREUR
    print(f"QR-code lu : {jeton}")
    return scanner_une_fois(services, jeton, args.salle)


def cmd_borne(services: Services, args) -> int:
    print(f"Borne d'entrée - salle {args.salle} - {services.qrcode}")
    if services.auth_borne:
        print(f"Authentifiée auprès de Keycloak en tant que client '{services.auth_borne.client_id}'")
    print("Collez un jeton ou le chemin d'une image PNG de QR-code ; 'q' pour quitter.")
    while True:
        try:
            ligne = input("\nscan> ").strip()
        except (EOFError, KeyboardInterrupt):
            print()
            return 0
        if ligne.lower() in ("q", "quit", "exit"):
            return 0
        if not ligne:
            continue
        jeton = ligne
        if ligne.lower().endswith(".png") and Path(ligne).is_file():
            try:
                jeton = lire_qr_image(Path(ligne))
            except RuntimeError as e:
                print(f"ERREUR : {e}")
                continue
        scanner_une_fois(services, jeton, args.salle)


def cmd_telephone(services: Services, args) -> int:
    """Simulates the mobile app: gets a QR code for the logged-in member and saves the image."""
    try:
        qr = services.generer_qr(args.token)
    except ErreurHttp as e:
        print(f"ERREUR : {e}")
        return CODE_ERREUR
    Path(args.sortie).write_bytes(base64.b64decode(qr["qrPngBase64"]))
    print(f"Jeton    : {qr['jeton']}")
    print(f"Expire le: {qr['expireLe']} (usage unique)")
    print(f"Image    : {args.sortie}")
    return 0


def cmd_scenario(services: Services, args) -> int:
    """End-to-end demo of use case 1 with a real Keycloak token."""
    attendus_ok = True

    def etape(titre: str):
        print(f"\n--- {titre}")

    def attendre(resultat: dict, decision: str, motif: str):
        nonlocal attendus_ok
        afficher_decision(resultat)
        ok = resultat.get("decision") == decision and resultat.get("motif") == motif
        attendus_ok &= ok
        print(f"    attendu {decision}/{motif} : {'OK' if ok else 'INATTENDU'}")

    try:
        usager = sub_du_jwt(args.token)
        print(f"Usager (sub du JWT) : {usager} - salle : {args.salle}")

        etape("1. Sans réservation : l'accès est refusé")
        jeton = services.generer_qr(args.token)["jeton"]
        if not args.deja_abonne:
            services.creer_abonnement(args.token)
            print("    abonnement de démo créé (souscription)")
        attendre(services.verifier(jeton, args.salle), "REFUSE", "NO_BOOKING")

        etape("2. L'usager réserve un créneau d'1 h (reservation, endpoint provisoire)")
        services.reserver_creneau(usager, args.salle, args.token)
        print("    créneau réservé, il commence maintenant")

        etape("3. Il présente son QR-code : la porte s'ouvre")
        attendre(services.verifier(jeton, args.salle), "AUTORISE", "OK")

        etape("4. Le même QR-code présenté une 2e fois : refusé (usage unique)")
        attendre(services.verifier(jeton, args.salle), "REFUSE", "QR_EXPIRED")

        etape("5. Un QR-code inventé : refusé")
        attendre(services.verifier("qr-code-invente", args.salle), "REFUSE", "QR_EXPIRED")
    except (ErreurHttp, ValueError) as e:
        print(f"ERREUR : {e}")
        return CODE_ERREUR

    print(f"\nScénario {'réussi' if attendus_ok else 'avec des résultats INATTENDUS'}.")
    return 0 if attendus_ok else CODE_REFUSE


def cmd_charge(services: Services, args) -> int:
    """Many concurrent scans with fake tokens: generates CPU load on the qrcode pods (HPA demo).
    Watch it with: kubectl -n gymflow get hpa -w   (Kong limits each client to 300 requests/min)."""
    statuts: dict[str, int] = {}

    def un_scan(i: int) -> str:
        try:
            return services.verifier(f"charge-{i}-{time.time_ns()}", args.salle).get("motif", "?")
        except ErreurHttp as e:
            return f"HTTP {e.statut}" if e.statut else "injoignable"

    debut = time.monotonic()
    with ThreadPoolExecutor(max_workers=args.paralleles) as pool:
        for resultat in pool.map(un_scan, range(args.requetes)):
            statuts[resultat] = statuts.get(resultat, 0) + 1
    duree = time.monotonic() - debut
    print(f"{args.requetes} scans en {duree:.1f} s ({args.requetes / duree:.0f}/s) : {statuts}")
    if "HTTP 429" in statuts:
        print("429 = limite de débit de Kong (300/min par client) atteinte.")
    return 0


# ----------------------------------------------------------------- main --------

def construire_parseur() -> argparse.ArgumentParser:
    p = argparse.ArgumentParser(description="Simulateur de la borne d'entrée GymFlow (cas 1).")
    p.add_argument("--url", default=URL_PAR_DEFAUT,
                   help=f"adresse publique (routeur), défaut {URL_PAR_DEFAUT} ou $GYMFLOW_URL")
    p.add_argument("-k", "--insecure", action="store_true",
                   help="accepter le certificat auto-signé de HAProxy")
    p.add_argument("--local", action="store_true",
                   help="services lancés en local (qrcode 8080, souscription 8081, reservation 8082)")
    p.add_argument("--borne-client", default=os.environ.get("GYMFLOW_BORNE_CLIENT"),
                   help="client Keycloak de la borne (secret dans $GYMFLOW_BORNE_SECRET) ; "
                        "sans cette option, les scans partent sans jeton")
    p.add_argument("--keycloak", default=None,
                   help="URL du realm, défaut <url>/auth/realms/gymflow "
                        "(en --local : http://localhost:8180/auth/realms/gymflow)")
    sous = p.add_subparsers(dest="commande", required=True)

    s = sous.add_parser("borne", help="borne interactive")
    s.add_argument("--salle", required=True)
    s.set_defaults(fonction=cmd_borne)

    s = sous.add_parser("verifier", help="un scan à partir d'un jeton")
    s.add_argument("--salle", required=True)
    s.add_argument("--jeton", required=True)
    s.set_defaults(fonction=cmd_verifier)

    s = sous.add_parser("image", help="un scan à partir d'une image PNG (opencv-python)")
    s.add_argument("--salle", required=True)
    s.add_argument("fichier")
    s.set_defaults(fonction=cmd_image)

    s = sous.add_parser("telephone", help="simule l'app mobile : obtient un QR-code (JWT requis)")
    s.add_argument("--token", required=True, help="JWT Keycloak de l'usager")
    s.add_argument("--sortie", default="qr.png")
    s.set_defaults(fonction=cmd_telephone)

    s = sous.add_parser("scenario", help="démo complète du cas 1 (JWT requis)")
    s.add_argument("--token", required=True, help="JWT Keycloak de l'usager")
    s.add_argument("--salle", default="salle-demo")
    s.add_argument("--deja-abonne", action="store_true", help="ne pas créer d'abonnement de démo")
    s.set_defaults(fonction=cmd_scenario)

    s = sous.add_parser("charge", help="charge pour la démo d'autoscaling (HPA)")
    s.add_argument("--salle", default="salle-charge")
    s.add_argument("--requetes", type=int, default=600)
    s.add_argument("--paralleles", type=int, default=20)
    s.set_defaults(fonction=cmd_charge)
    return p


def main(argv: list[str] | None = None) -> int:
    # Redirected/piped output (Git Bash, files): UTF-8 so that accents stay readable
    if not sys.stdout.isatty() and hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    args = construire_parseur().parse_args(argv)
    services = Services.locaux() if args.local else Services.depuis_passerelle(args.url, args.insecure)
    if args.borne_client:
        secret = os.environ.get("GYMFLOW_BORNE_SECRET")
        if not secret:
            print("ERREUR : --borne-client donné mais la variable GYMFLOW_BORNE_SECRET est vide")
            return CODE_ERREUR
        realm = args.keycloak or ("http://localhost:8180/auth/realms/gymflow" if args.local
                                  else f"{args.url.rstrip('/')}/auth/realms/gymflow")
        services.auth_borne = AuthBorne(realm, args.borne_client, secret, services.contexte_ssl)
    return args.fonction(services, args)


if __name__ == "__main__":
    sys.exit(main())
