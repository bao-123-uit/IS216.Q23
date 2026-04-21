package com.goatweddings.modules.ai.service;

import com.goatweddings.modules.ai.dto.ReportInsightResponse;

/**
 * GoatAI smart report service: revenue forecast, narrative summary, and marketing strategies.
 */
public interface ReportInsightService {

    /**
     * Generates a full AI report insight for the given month/year.
     *
     * @param month 1–12
     * @param year  e.g. 2026
     * @return combined insight response
     */
    ReportInsightResponse getReportInsight(int month, int year);
}
