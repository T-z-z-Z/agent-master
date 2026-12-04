package com.chengming.med.modules.personal.dto;

public record PersonalSummary(
        long consultations,
        long healthRecords,
        long reports,
        long favorites,
        long unreadNotifications
) {
}
