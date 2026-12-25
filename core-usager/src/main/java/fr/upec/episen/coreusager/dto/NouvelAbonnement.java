package fr.upec.episen.coreusager.dto;
public record NouvelAbonnement(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=50) String formule,@jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(366) Integer dureeJours) {}

