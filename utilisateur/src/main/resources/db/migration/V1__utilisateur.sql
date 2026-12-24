CREATE TABLE utilisateur (
    id UUID PRIMARY KEY,
    keycloak_id VARCHAR(64) NOT NULL UNIQUE,
    email VARCHAR(150) NOT NULL UNIQUE,
    prenom VARCHAR(100),
    nom VARCHAR(100),
    telephone VARCHAR(30),
    adresse VARCHAR(255),
    date_naissance DATE,
    cree_le TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modifie_le TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_utilisateur_keycloak_id ON utilisateur (keycloak_id);
