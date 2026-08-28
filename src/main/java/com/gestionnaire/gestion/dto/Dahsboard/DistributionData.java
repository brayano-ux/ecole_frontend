package com.gestionnaire.gestion.dto.dashboard;

import java.util.List;

public record DistributionData(
        List<String> labels,
        List<Integer> counts
) {}