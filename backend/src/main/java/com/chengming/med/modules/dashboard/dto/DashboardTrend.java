package com.chengming.med.modules.dashboard.dto;

public record DashboardTrend(String date, long consultations, long aiCalls, long completed) {
}
