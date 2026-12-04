package com.chengming.med.modules.healthconsult;

public record ReportBrief(long id, long patientId, String reportType, String hospital, String interpretation) {
}
