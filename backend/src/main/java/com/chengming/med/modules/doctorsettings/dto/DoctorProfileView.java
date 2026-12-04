package com.chengming.med.modules.doctorsettings.dto;

public record DoctorProfileView(
        long userId,
        String username,
        String realName,
        String title,
        String introduction,
        Long departmentId,
        String departmentName,
        String workStatus,
        String phone,
        String email
) {
}
