# scanner – entrance scanner simulator (use case 1)

Simulates the QR-code scanner at the entrance of a gym, and the member's phone.
Python 3.10+, **standard library only** (optional: `pip install opencv-python` to read a
QR code from a PNG image). Not a microservice: it runs on a PC, outside the cluster, and is not
part of the CI/CD.

```
phone (telephone)  ── GET  /api/qrcode/acces/qr        (Keycloak JWT) ─> QR code (2 min, single use)
scanner (borne)    ── POST /api/qrcode/acces/verifier  {jeton, salleId} ─> AUTORISE | REFUSE + reason
```

## Commands

The default address is `https://172.31.252.177` (`--url` or `$GYMFLOW_URL` to change it).
`-k` accepts the self-signed certificate of HAProxy.

| Command | What it does |
|---|---|
| `python scanner.py -k borne --salle salle-1` | interactive scanner: paste a token or a PNG path, `q` to quit |
| `python scanner.py -k verifier --salle salle-1 --jeton <JETON>` | one scan; exit code 0 = open, 1 = refused, 2 = error |
| `python scanner.py -k image --salle salle-1 qr.png` | one scan from a QR-code image (opencv-python) |
| `python scanner.py -k telephone --token <JWT> --sortie qr.png` | the phone: gets a QR code, saves the image |
| `python scanner.py -k scenario --token <JWT> --salle salle-1` | full demo, see below |
| `python scanner.py -k charge --requetes 600 --paralleles 20` | load for the autoscaling demo (`kubectl -n gymflow get hpa -w`) |

`--local` targets services started on the PC with `./mvnw spring-boot:run`
(qrcode :8080, souscription :8081, reservation :8082).

## Scanner authentication

When qrcode runs with `gymflow.borne.authentification=true`, the scanner must send its own JWT.
It is a Keycloak confidential client: it gets the token with the client credentials grant and
keeps it until shortly before it expires.

```bash
export GYMFLOW_BORNE_SECRET=<secret of the client>     # never on the command line
python scanner.py -k --borne-client borne borne --salle salle-1
```

`--borne-client` can also come from `$GYMFLOW_BORNE_CLIENT`. The realm URL defaults to
`<url>/auth/realms/gymflow` (`http://localhost:8180/auth/realms/gymflow` with `--local`);
`--keycloak` changes it. Without `--borne-client`, scans are sent without a token.

When the scanner itself is rejected, the screen says why instead of a raw HTTP code (the door
stays closed, exit code 2): `BORNE NON AUTHENTIFIEE` (401, or Keycloak refused the client),
`BORNE NON AUTORISEE` (403, no `borne` role), `TROP DE REQUETES` (429, Kong rate limit),
`PANNE DU CONTROLE D'ACCES` (5xx), `SERVICE INJOIGNABLE`.

## End-to-end demo (`scenario`)

Needs a Keycloak token of a member (realm `gymflow`). The member id is the `sub` of the token.

1. QR code obtained, demo subscription created, **no booking** → `REFUSE / NO_BOOKING`
2. a one-hour slot is booked (temporary reservation endpoint)
3. the same QR code is scanned → `AUTORISE / OK`, the door opens
4. scanned again → `REFUSE / QR_EXPIRED` (single use)
5. invented QR code → `REFUSE / QR_EXPIRED`

`--deja-abonne` skips the subscription creation.

## Tests

```bash
python -m unittest -v      # against a fake GymFlow started by the tests, no network needed
```
