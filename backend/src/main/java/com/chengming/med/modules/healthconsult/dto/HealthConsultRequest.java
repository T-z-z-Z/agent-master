package com.chengming.med.modules.healthconsult.dto;

public record HealthConsultRequest(String type, String question, Long reportId) {
}
