-- Subscriptions of the members. usager_id = "sub" claim of the Keycloak token.
-- Dates are stored with their time zone (the containers run in UTC).
CREATE TABLE abonnement (
    id          UUID                     PRIMARY KEY,
    usager_id   VARCHAR(64)              NOT NULL,
    formule     VARCHAR(50)              NOT NULL,
    date_debut  TIMESTAMP WITH TIME ZONE NOT NULL,
    date_fin    TIMESTAMP WITH TIME ZONE NOT NULL,
    statut      VARCHAR(20)              NOT NULL,
    cree_le     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_abonnement_statut CHECK (statut IN ('ACTIF', 'SUSPENDU', 'RESILIE')),
    CONSTRAINT ck_abonnement_dates  CHECK (date_fin > date_debut)
);

-- Access check: "does this member have an active subscription right now?"
CREATE INDEX idx_abonnement_usager ON abonnement (usager_id, date_fin);
