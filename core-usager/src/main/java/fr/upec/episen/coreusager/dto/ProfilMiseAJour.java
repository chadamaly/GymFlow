package fr.upec.episen.coreusager.dto;
public record ProfilMiseAJour(@jakarta.validation.constraints.Size(max=100) String prenom,@jakarta.validation.constraints.Size(max=100) String nom,@jakarta.validation.constraints.Size(max=30) String telephone,@jakarta.validation.constraints.Size(max=255) String adresse,java.time.LocalDate dateNaissance) {}

