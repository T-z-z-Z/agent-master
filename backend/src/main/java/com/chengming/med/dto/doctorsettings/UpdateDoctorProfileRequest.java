package com.chengming.med.dto.doctorsettings;



public record UpdateDoctorProfileRequest(
        String realName,
        String title,
        String introduction,
        String phone,
        String email
) {
}
