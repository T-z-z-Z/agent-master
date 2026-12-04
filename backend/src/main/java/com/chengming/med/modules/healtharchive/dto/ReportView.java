package com.chengming.med.modules.healtharchive.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ReportView(
        long id,
        String reportType,
        String hospital,
        LocalDate reportDate,
        String interpretation,
        LocalDateTime interpretedAt,
        String status,
        String originalName,
        String mimeType,
        long fileSize
) {
}
