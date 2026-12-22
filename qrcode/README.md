# qrcode – gym access with a QR code (use case 1)

A member shows a QR code on their phone at the entrance scanner; the door opens only if the
member has an **active subscription** and a **booked one-hour slot in progress** in that gym.

## Where this service sits in the architecture

The target architecture (subject, Figure 1, and the project diagram) keeps its
**Back For** and **Core Orchestration** layers:

```
Mobile app ─> Back For App Mobile ─> Core Orchestration Portail & App Usager ─┐
Scanner ───────────────────────────> Core Orchestration Contrôle d'accès ─────┼─> Accès QR-Code (×3)
                                                                              ├─> Souscription
                                                                              └─> Planning & Réservation
```

**Version 1:** the *Core Orchestration Contrôle d'accès* is hosted **inside this service**, in
the package `fr.upec.episen.qrcode.orchestration`, so that no new service has to be added to
the CI/CD and the cluster yet. It is isolated so that it can be extracted into its own service
later without rewriting:

- it calls souscription and reservation only through the interfaces `AbonnementClient` and
  `ReservationClient`;
- it uses the qrcode domain only for two things (check a token, write the access log); once
  extracted, these become REST calls to qrcode.

The Back For App Mobile is not built yet: in version 1 the app (or curl) calls this service
directly through Kong.

## Endpoints

Public URL: `https://<router address>/api/qrcode/...` (Kong strips `/api/qrcode`).

| Method and path | Auth | Role |
|---|---|---|
| `GET /acces/qr` | Keycloak JWT | issues a QR token for the member (`sub` of the token): `{jeton, expireLe, qrPngBase64}` |
| `POST /acces/verifier` | scanner JWT with realm role `borne` if `gymflow.borne.authentification=true`, none otherwise | body `{jeton, salleId}` → `{decision: AUTORISE\|REFUSE, motif}` |
| `GET /actuator/health/**` | none | Kubernetes probes |

**QR token:** 128 random bits (`SecureRandom`), base64url, valid **2 min**. Only its SHA-256
fingerprint is stored (`qr_jeton`), so the replicas share it through the database and no
signing key is needed. Expired tokens are purged every minute.

**Access decision** (`POST /acces/verifier`):

1. unknown or expired token → `REFUSE` / `QR_EXPIRED` (not distinguished on purpose);
2. souscription and reservation are asked **in parallel**, within **2 s** overall
   (HTTP timeouts: connect 500 ms, read 2 s);
3. `AUTORISE` / `OK` only if both say yes. Otherwise `REFUSE` with `SUBSCRIPTION_INACTIVE`,
   `NO_BOOKING` or, if a call failed or was too slow, `SERVICE_INDISPONIBLE` (**fail-closed**).
   A certain "no" is reported before a failure;
4. a granted token is **consumed**: a QR code opens the door only once (atomic delete, so two
   simultaneous scans cannot both enter);
5. **every** decision is written to `journal_acces`, including unknown tokens.

The answer is always **HTTP 200** with `{decision, motif}`: the check worked, a refusal is a
normal business answer. 401/403 stay reserved for "caller not allowed" (gateway, scanner
authentication) and 5xx for "qrcode itself failed", so the scanner never confuses them.

## Scanner authentication

A scanner is a machine, so it has its own Keycloak identity: a **confidential client** with a
service account (client credentials grant) holding the realm role `borne`. The scanner gets a
JWT from Keycloak and sends it with each scan. Kong is meant to check it first; qrcode checks it
again (defence in depth), so a member token on `POST /acces/verifier` gets 403 and no token 401.
The member keeps their own identity: `GET /acces/qr` uses the member's JWT and the QR token is
bound to its `sub`.

Off by default in `application.properties` (`gymflow.borne.authentification=false`), on in the
cluster (`infra/k8s/apps/qrcode.yaml`):

1. realm `gymflow`: `infra/keycloak/client-borne.sh https://<router IP>/auth` (with `INSECURE=1`
   for the self-signed certificate) creates the realm role `borne`, the confidential client
   `borne` and gives the role to its service account. It can be run again safely and prints the
   client secret. Only the scanner needs that secret: qrcode checks tokens with the realm public
   keys, so the secret goes neither to the repository nor to Kubernetes;
2. qrcode: `GYMFLOW_BORNE_AUTHENTIFICATION=true` (Deployment env);
3. Kong: plugin `jwt-keycloak` on the qrcode route, so the gateway rejects requests without a
   valid realm token before they reach the pods;
4. scanner: `--borne-client borne` and the secret in `$GYMFLOW_BORNE_SECRET`.

Realm roles are read from the `realm_access.roles` claim and become `ROLE_<role>`.

## Calls to other services

| Service | Call (inside the cluster) | Status |
|---|---|---|
| souscription | `GET http://souscription:8080/interne/abonnements/actif?usagerId=&instant=` → `{"actif": bool}` | done |
| reservation | `GET http://reservation:8080/reservations/en-cours?usagerId=&salleId=&instant=` → `{"reservee": bool}` | **temporary** endpoint in `reservation/.../provisoire` (in-memory bookings, demo only), to be replaced by use case 2 with the same contract |

`instant` is ISO-8601 in UTC (e.g. `2026-12-20T10:00:00Z`); `usagerId` is the Keycloak `sub`.

## Configuration (`application.properties`, overridable by environment variables)

| Property | Default | Role |
|---|---|---|
| `gymflow.reservation.mode` | `http` | `http` calls the reservation service; `stub` answers from the list below without any call (`GYMFLOW_RESERVATION_MODE=stub`) |
| `gymflow.reservation.stub.usagers-avec-reservation` | empty | stub only: comma-separated `sub` of members who "have a booking" |
| `gymflow.reservation.url` / `gymflow.souscription.url` | `http://<service>:8080` | internal addresses |
| `gymflow.acces.delai-max` | `2s` | time budget of the two parallel calls |
| `gymflow.http.connect-timeout` / `read-timeout` | `500ms` / `2s` | HTTP client timeouts |
| `gymflow.qr.duree-vie` | `120s` | token lifetime |
| `gymflow.borne.authentification` | `false` | `true`: `POST /acces/verifier` needs a scanner JWT (`GYMFLOW_BORNE_AUTHENTIFICATION=true`) |
| `gymflow.borne.role` | `borne` | realm role of the scanner service accounts |

Database, Kafka and Keycloak settings come from the platform (see `infra/README.md`, section 9).
Deployment: 3 to 6 replicas (`infra/k8s/apps/hpa-qrcode.yaml`).

## Tables (Flyway, `src/main/resources/db/migration`)

- `qr_jeton` – fingerprint, member, issue and expiry dates
- `journal_acces` – member (null if the token was unknown), gym, time, decision, reason

## Known limits of version 1

- Scanner authentication needs the Keycloak client `borne` in the cluster realm (step 1 above):
  without it, scanners get 401.
- A scanner token is not bound to one gym: any authenticated scanner may send any `salleId`.
- The reservation side is a temporary in-memory endpoint (bookings lost on restart).
- souscription's `/interne/**` is reachable through Kong until the gateway blocks it.

## Run and test

```bash
./mvnw verify            # tests: H2 in memory locally, real PostgreSQL in the CI
./mvnw spring-boot:run   # needs Docker: compose.yaml starts PostgreSQL
```
