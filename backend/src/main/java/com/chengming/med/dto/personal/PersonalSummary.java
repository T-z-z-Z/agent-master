package com.chengming.med.dto.personal;



public record PersonalSummary(
        long consultations,
        long healthRecords,
        long reports,
        long favorites,
        long unreadNotifications
) {
}
