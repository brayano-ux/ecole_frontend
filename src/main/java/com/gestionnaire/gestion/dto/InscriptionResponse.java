package com.gestionnaire.gestion.dto;

import java.time.LocalDate;

public record InscriptionResponse(
        Long id,
        Long eleveId,
        String eleveNomComplet,
        Long classeId,
        String classeNom,
        String anneeScolaire,
        LocalDate dateInscription,
        Boolean redoublant
) {}