package com.chengming.med.modules.user;

import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.auth.CurrentUser;
import com.chengming.med.common.auth.UserContext;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.user.dto.PatientProfileView;
import com.chengming.med.modules.user.dto.UpdatePatientProfileRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 患者个人资料与健康基础信息。仅允许患者维护本人数据。
 */
@Service
public class PatientProfileService {

    private static final Set<String> GENDERS = Set.of("female", "male", "other", "unknown");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1\\d{10}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final PatientProfileRepository repository;
    private final AuditService auditService;

    public PatientProfileService(PatientProfileRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    public PatientProfileView getMyProfile() {
        CurrentUser user = UserContext.require();
        if (!user.isPatient()) {
            throw AppException.forbidden("仅患者可访问个人健康资料");
        }
        PatientProfileView profile = repository.find(user.id());
        if (profile == null) {
            throw AppException.notFound("患者资料不存在");
        }
        return profile;
    }

    @Transactional
    public PatientProfileView updateMyProfile(UpdatePatientProfileRequest request) {
        CurrentUser user = UserContext.require();
        if (!user.isPatient()) {
            throw AppException.forbidden("仅患者可维护个人健康资料");
        }
        if (request == null) {
            throw AppException.badRequest("资料内容不能为空");
        }
        String nickname = trim(request.nickname());
        if (nickname.length() < 2 || nickname.length() > 64) {
            throw AppException.badRequest("昵称长度需在 2-64 个字符之间");
        }
        String gender = request.gender() == null ? "unknown" : request.gender();
        if (!GENDERS.contains(gender)) {
            throw AppException.badRequest("性别取值不合法");
        }
        LocalDate birthDate = request.birthDate();
        if (birthDate != null && (birthDate.isAfter(LocalDate.now()) || birthDate.isBefore(LocalDate.of(1900, 1, 1)))) {
            throw AppException.badRequest("出生日期不合法");
        }
        validateDecimal(request.heightCm(), new BigDecimal("50"), new BigDecimal("250"), "身高需在 50-250 厘米之间");
        validateDecimal(request.weightKg(), new BigDecimal("2"), new BigDecimal("300"), "体重需在 2-300 千克之间");

        String phone = trim(request.phone());
        if (!phone.isEmpty() && !PHONE_PATTERN.matcher(phone).matches()) {
            throw AppException.badRequest("手机号格式不正确");
        }
        if (!phone.isEmpty() && repository.phoneUsedByOther(phone, user.id())) {
            throw AppException.conflict("该手机号已被其他账号使用");
        }
        String email = trim(request.email());
        if (!email.isEmpty() && !EMAIL_PATTERN.matcher(email).matches()) {
            throw AppException.badRequest("邮箱格式不正确");
        }

        PatientProfileView before = repository.find(user.id());
        repository.updateProfile(user.id(), nickname, gender, birthDate, request.heightCm(), request.weightKg(),
                emptyToNull(request.allergyHistory()), emptyToNull(request.pastMedicalHistory()));
        repository.updateContact(user.id(), before == null ? nickname : before.displayName(),
                phone.isEmpty() ? null : phone, email.isEmpty() ? null : email);
        auditService.record("patient.profile.update", "patient_profile", user.id(), null,
                "{\"nickname\":\"" + escape(nickname) + "\"}");
        return repository.find(user.id());
    }

    private void validateDecimal(BigDecimal value, BigDecimal min, BigDecimal max, String message) {
        if (value != null && (value.compareTo(min) < 0 || value.compareTo(max) > 0)) {
            throw AppException.badRequest(message);
        }
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
