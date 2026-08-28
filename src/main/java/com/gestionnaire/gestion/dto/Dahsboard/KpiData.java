package com.gestionnaire.gestion.dto.dashboard;

public record KpiData(
        Integer totalStudents,
        String totalStudentsEvolution,
        Double presenceRate,
        String presenceRateEvolution,
        Double generalAverage,
        String generalAverageEvolution,
        Integer activeAlerts,
        String activeAlertsEvolution
) {}