package com.gestionnaire.gestion.dto.dashboard;

public record DashboardStats(
        KpiData kpis,
        DistributionData distribution,
        EvolutionData evolution,
        FinanceData finance
) {}