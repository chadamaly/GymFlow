/**
 * Core Orchestration "Contrôle d'accès" (architecture diagram, use case 1).
 *
 * <p>In the target architecture this orchestrator is its own service, between the API gateway
 * and the microservices (scanner -> Kong -> Core Contrôle d'accès -> Accès QR-Code,
 * Souscription, Planning/Réservation). For version 1 it is hosted inside the qrcode service,
 * in this package only, to avoid adding a service to the CI/CD and the cluster.
 *
 * <p>It is built to be extracted later without rewriting: it only depends on
 * {@link fr.upec.episen.qrcode.orchestration.AbonnementClient},
 * {@link fr.upec.episen.qrcode.orchestration.ReservationClient} and on two narrow uses of the
 * qrcode domain (token check, access log). Once extracted, those two become REST calls to qrcode.
 */
package fr.upec.episen.qrcode.orchestration;
