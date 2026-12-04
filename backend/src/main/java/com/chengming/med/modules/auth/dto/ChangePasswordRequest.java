package com.chengming.med.modules.auth.dto;

public record ChangePasswordRequest(String oldPassword, String newPassword) {
}
