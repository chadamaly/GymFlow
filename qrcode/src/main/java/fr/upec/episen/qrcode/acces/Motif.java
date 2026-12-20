package fr.upec.episen.qrcode.acces;

/** Reason of an access decision (stored in journal_acces.motif, returned to the scanner). */
public enum Motif {
    /** Access granted: valid token, active subscription and booked slot in progress. */
    OK,
    /** Unknown or expired QR token (deliberately not distinguished: an expired token is purged anyway). */
    QR_EXPIRED,
    /** No active subscription. */
    SUBSCRIPTION_INACTIVE,
    /** No booked slot in progress in this gym. */
    NO_BOOKING,
    /** A service did not answer in time or failed: refused by default (fail-closed). */
    SERVICE_INDISPONIBLE
}
