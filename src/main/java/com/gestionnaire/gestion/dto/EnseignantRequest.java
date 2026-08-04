package com.gestionnaire.gestion.dto;

public record EnseignantRequest(
        String nom,
        String prenom,
        String matiere,
        String telephone,
        String email
) {}