package com.chengming.med.dto.auth;



public record ChangePasswordRequest(String oldPassword, String newPassword) {
}
