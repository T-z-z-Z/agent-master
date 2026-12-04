package com.chengming.med.modules.user.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record UpdatePatientProfileRequest(
        String nickname,
        String gender,
        LocalDate birthDate,
        BigDecimal heightCm,
        BigDecimal weightKg,
        String allergyHistory,
        String pastMedicalHistory,
        String phone,
        String email
) {
}
