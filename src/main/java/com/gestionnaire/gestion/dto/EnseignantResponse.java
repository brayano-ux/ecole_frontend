package com.gestionnaire.gestion.dto;

public record EnseignantResponse(
        Long id,
        String nom,
        String prenom,
        String matiere,
        String telephone,
        String email
) {}