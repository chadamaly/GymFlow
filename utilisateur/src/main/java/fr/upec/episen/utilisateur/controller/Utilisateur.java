package fr.upec.episen.utilisateur.controller;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "utilisateur")
public class Utilisateur {
    @Id
    private UUID id;

    @Column(name = "keycloak_id", nullable = false, unique = true, length = 64)
    private String keycloakId;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(length = 100)
    private String prenom;
    
    @Column(length = 100)
    private String nom;
    @Column(length = 30)
    private String telephone;
    @Column(length = 255)
    private String adresse;
    @Column(name = "date_naissance")
    private LocalDate dateNaissance;
    @Column(name = "cree_le", nullable = false, insertable = false, updatable = false)
    private Instant creeLe;
    @Column(name = "modifie_le", nullable = false, insertable = false, updatable = false)
    private Instant modifieLe;

    protected Utilisateur() {}
    public Utilisateur(String keycloakId, String email, String prenom, String nom) {
        this.id = UUID.randomUUID(); this.keycloakId = keycloakId; this.email = email;
        this.prenom = prenom; this.nom = nom;
    }
    public void mettreAJour(String prenom, String nom, String telephone, String adresse, LocalDate dateNaissance) {
        this.prenom = prenom; this.nom = nom; this.telephone = telephone;
        this.adresse = adresse; this.dateNaissance = dateNaissance;
    }
    public UUID getId() { return id; }
    public String getKeycloakId() { return keycloakId; }
    public String getEmail() { return email; }
    public String getPrenom() { return prenom; }
    public String getNom() { return nom; }
    public String getTelephone() { return telephone; }
    public String getAdresse() { return adresse; }
    public LocalDate getDateNaissance() { return dateNaissance; }
    public Instant getCreeLe() { return creeLe; }
    public Instant getModifieLe() { return modifieLe; }
}
