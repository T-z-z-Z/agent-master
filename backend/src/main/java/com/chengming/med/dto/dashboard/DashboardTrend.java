package com.chengming.med.dto.dashboard;



public record DashboardTrend(String date, long consultations, long aiCalls, long completed) {
}
