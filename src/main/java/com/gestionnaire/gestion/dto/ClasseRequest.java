package com.gestionnaire.gestion.dto;

import jakarta.validation.constraints.NotBlank;

public record ClasseRequest(
        @NotBlank(message = "Le nom de la classe est obligatoire.") String nom,
        @NotBlank(message = "Le niveau est obligatoire.") String niveau,
        Long professeurPrincipalId
) {}