package com.gestionnaire.gestion.dto.dashboard;

import java.util.List;

public record EvolutionSeries(
        String label,
        List<Double> points
) {}