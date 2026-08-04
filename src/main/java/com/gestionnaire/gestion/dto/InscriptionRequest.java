package com.gestionnaire.gestion.dto;

import java.time.LocalDate;

public record InscriptionRequest(
        Long eleveId,
        Long classeId,
        String anneeScolaire,
        LocalDate dateInscription,
        Boolean redoublant
) {}