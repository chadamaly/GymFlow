# GymFlow

Information system for a national franchise of **gyms**: franchise managers, gyms, coaches and physical trainers, and the members who book classes and sessions and enter the gym with a QR code.

Project: a containerized **microservices architecture**, deployed on the EPISEN infrastructure, focused on
three use cases.

[![CI](https://github.com/chadamaly/GymFlow/actions/workflows/ci.yml/badge.svg)](https://github.com/chadamaly/GymFlow/actions/workflows/ci.yml)
[![CD](https://github.com/chadamaly/GymFlow/actions/workflows/cd.yml/badge.svg)](https://github.com/chadamaly/GymFlow/actions/workflows/cd.yml)

---

## Use cases

| # | Use case | What it shows |
|---|---|---|
| 1 | **Gym access with a QR code** – a member shows the QR code of their phone at the entrance scanner; the door opens only with a booked one-hour slot and an active subscription | synchronous calls between services, stateless service scaled to 3+ replicas (autoscaling) |
| 2 | **Coach notification** – the coach is notified in real time of each new registration to one of their classes, and alerted 2 hours before a class with nobody registered | message bus (**Kafka**) + **WebSocket** |
| 3 | **Account creation** – a member creates an account before subscribing; the account is enrolled in the identity provider | **Keycloak** (OIDC / JWT), token checked by the API gateway |

## Architecture

```
 Member web portal · Pro portal · Mobile app · QR scanner
                         │ HTTPS
               HAProxy + Keepalived (fail-over, virtual IP)
                         │
               Kong API gateway (routes, JWT, rate limiting)
                         │
      Back-for-front ─> Core orchestration ─> microservices
                                              ├── utilisateur   accounts & profiles (Keycloak admin client)
                                              ├── reservation   planning, sessions, registrations (Kafka producer, 2-hour alert)
                                              ├── qrcode        gym access control (×3, autoscaled)
                                              ├── souscription  subscriptions
                                              └── notification  coach notifications (Kafka consumer, WebSocket)
                         │                          │
                 Kafka (KRaft)              PostgreSQL 18 – one database per microservice
                 topic gymflow.inscriptions Keycloak 26 – identity provider
```

Everything runs in **containers orchestrated by K3s** (Kubernetes) on VMs of the school vSphere,
behind a router that isolates the project's private network. The full architecture diagram is in
the project documents (`GymFlow_Architecture_Outils_Reseau.drawio`).

## Tech stack

| Area | Technologies |
|---|---|
| Microservices | Java 21, Spring Boot 4 (Web MVC, Data JPA, Actuator, Security / OAuth2 resource server, Spring Kafka, WebSocket) |
| Front ends | Angular (served by Nginx), Flutter mobile app, Python scanner simulator |
| Messaging | Apache Kafka (KRaft mode) |
| Identity | Keycloak 26 (OIDC, JWT) |
| Data | PostgreSQL 18, one database and one user per microservice |
| Platform | K3s (Kubernetes), Kong API gateway (DB-less), HAProxy + Keepalived |
| Infrastructure as code | Ansible (VM provisioning on vCenter + configuration), Ansible Vault |
| CI/CD | GitHub Actions (CI on GitHub runners, deployment by a self-hosted runner), images on GHCR |

## Repository layout

```
GymFlow/
├── utilisateur/      microservice – accounts & profiles (use case 3)
├── reservation/      microservice – planning & registrations (use cases 1 and 2)
├── qrcode/           microservice – gym access with QR code (use case 1)
├── souscription/     microservice – subscriptions (use case 1)
├── notification/     microservice – coach notifications (use case 2)
├── infra/            infrastructure as code: Ansible, Kubernetes manifests, Dockerfile template
│   └── README.md     full infrastructure documentation
└── .github/workflows CI (ci.yml) and CD (cd.yml)
```

Each microservice is a Maven project with its own `Dockerfile`, its own database and its own
Kubernetes manifest (`infra/k8s/apps/<service>.yaml`).

## Working on a microservice

**Run it locally**

```bash
cd <service>
./mvnw spring-boot:run          # the local compose.yaml starts its dependencies (Spring Boot Docker Compose support)
./mvnw verify                   # build + tests, as the CI does
docker build -t <service> .     # build the image, as the CD does
```

**Contribute**

1. Create a branch and an Issue for your task.
2. Open a Pull Request to `main`: the **CI** builds and tests every service and checks the Dockerfiles.
3. After one review and a green CI, merge: the **CD** builds the images, pushes them to GHCR and
   deploys them on the cluster automatically.

`main` is protected: no direct push, Pull Request with a green CI and one approval required.

**Deployment contract** – a service can be deployed if it listens on port **8080**, keeps its
`Dockerfile` at the root of its folder, exposes `/actuator/health` **without authentication**, and
reads its configuration from environment variables (database, Kafka and Keycloak settings are
injected by the platform). Details: [infra/README.md – section 9](infra/README.md#9-deploying-a-microservice-contract-for-the-developers).

## Use case 2 – coach notification: how to try it

```
reservation (POST /cours/{id}/inscriptions) ──Kafka gymflow.inscriptions──> notification ──WebSocket──> Pro portal
reservation (every minute: course starts in < 2 h and nobody registered) ──COURS_VIDE──┘
```

| What | Where |
|---|---|
| Pro portal (live notifications + demo buttons) | `https://<router address>/api/notification/portail-pro/` |
| Plan a course (`coachId`, `titre`, `debut`, `capacite`) | `POST /api/reservation/cours` |
| Register a member | `POST /api/reservation/cours/{id}/inscriptions` `{"usagerId":"u1"}` |
| Coach agenda | `GET /api/reservation/cours?coachId=coach-1` |
| Notification history | `GET /api/notification/notifications?coachId=coach-1` |
| WebSocket | `wss://<router address>/api/notification/ws/notifications?coachId=coach-1` |

Kafka message (JSON, key = `coachId`): `{eventId, type, coursId, coachId, titre, debut, usagerId, nbInscrits, capacite, survenuLe}`
with `type` = `INSCRIPTION_CREEE` or `COURS_VIDE`.

Locally: run both services with `./mvnw spring-boot:run` (each `compose.yaml` starts PostgreSQL and Kafka;
give the second service another port, e.g. `SERVER_PORT=8081`).

## Deployment

| | |
|---|---|
| Website | `https://<router address>/` (school network, self-signed certificate) |
| A microservice | `https://<router address>/api/<service>/...` |
| Keycloak | `https://<router address>/auth/` |

How the infrastructure is built, secured, deployed and rebuilt from scratch:
**[infra/README.md](infra/README.md)**.

## Team

| Member | Responsibility |
|---|---|
| *Clara Adamaly* | Infrastructure, network, CI/CD |
| *name* | Use case 3 – account creation + Keycloak |
| *name* | Use case 2 – coach notification (Kafka + WebSocket) – services `reservation` and `notification`, Pro portal |
| *name* | Use case 1 – gym access with QR code |

## Roadmap

- [x] Infrastructure: private network, VMs provisioned with Ansible, K3s cluster, PostgreSQL,
      HAProxy/Keepalived fail-over, Kong, Kafka, Keycloak
- [x] CI/CD: tests on every Pull Request, automatic deployment on every merge
- [ ] Use cases 1, 2 and 3 implemented end to end
- [ ] Kong JWT plugin wired to the Keycloak realm

