-- QR-code tokens. The token itself is never stored, only its SHA-256 fingerprint (hex):
-- a database leak does not give valid tokens. The 3 replicas share this table,
-- so any pod can check a token issued by another one (no shared signing key needed).
CREATE TABLE qr_jeton (
    id         UUID                     PRIMARY KEY,
    usager_id  VARCHAR(64)              NOT NULL,
    empreinte  VARCHAR(64)              NOT NULL,
    emis_le    TIMESTAMP WITH TIME ZONE NOT NULL,
    expire_le  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_qr_jeton_empreinte UNIQUE (empreinte)
);

CREATE INDEX idx_qr_jeton_usager ON qr_jeton (usager_id, expire_le);

-- Every access decision taken at a scanner (audit + demo).
CREATE TABLE journal_acces (
    id          UUID                     PRIMARY KEY,
    usager_id   VARCHAR(64),
    salle_id    VARCHAR(64)              NOT NULL,
    horodatage  TIMESTAMP WITH TIME ZONE NOT NULL,
    decision    VARCHAR(10)              NOT NULL,
    motif       VARCHAR(40)              NOT NULL,
    CONSTRAINT ck_journal_acces_decision CHECK (decision IN ('AUTORISE', 'REFUSE'))
);

CREATE INDEX idx_journal_acces_usager ON journal_acces (usager_id, horodatage);
