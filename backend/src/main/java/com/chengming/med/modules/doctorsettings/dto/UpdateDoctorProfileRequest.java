package com.chengming.med.modules.doctorsettings.dto;

public record UpdateDoctorProfileRequest(
        String realName,
        String title,
        String introduction,
        String phone,
        String email
) {
}
