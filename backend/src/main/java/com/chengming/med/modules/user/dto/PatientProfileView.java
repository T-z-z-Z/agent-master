package com.chengming.med.modules.user.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PatientProfileView(
        long userId,
        String username,
        String displayName,
        String nickname,
        String gender,
        LocalDate birthDate,
        Integer age,
        BigDecimal heightCm,
        BigDecimal weightKg,
        String allergyHistory,
        String pastMedicalHistory,
        String phone,
        String email
) {
}
