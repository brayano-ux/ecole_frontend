package com.gestionnaire.gestion.dto.dashboard;

import java.util.List;

public record EvolutionData(
        List<String> labels,
        List<EvolutionSeries> series
) {}