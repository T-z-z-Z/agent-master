package com.chengming.med.domain.healthconsult;



public record ReportBrief(long id, long patientId, String reportType, String hospital, String interpretation) {
}
