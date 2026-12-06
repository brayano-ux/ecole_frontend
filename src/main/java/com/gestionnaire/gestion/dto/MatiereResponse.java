package com.gestionnaire.gestion.dto;

import java.util.List;

/** Matière, avec son coefficient (et son enseignant) dans chaque classe où elle est enseignée. */
public record MatiereResponse(Long id, String nom, Integer coefficient, List<AffectationMatiereResponse> classes, String groupe) {}
