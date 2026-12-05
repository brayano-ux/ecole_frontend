package com.gestionnaire.gestion.dto;

public record ClasseResponse(
        Long id,
        String nom,
        String niveau,
        Long professeurPrincipalId,
        String professeurPrincipalNom
) {}