package com.chengming.med.dto.doctorsettings;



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
