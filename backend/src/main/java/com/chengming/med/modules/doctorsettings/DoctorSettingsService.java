package com.chengming.med.modules.doctorsettings;

import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.auth.CurrentUser;
import com.chengming.med.common.auth.UserContext;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.doctorsettings.dto.DepartmentView;
import com.chengming.med.modules.doctorsettings.dto.DoctorProfileView;
import com.chengming.med.modules.doctorsettings.dto.UpdateDoctorProfileRequest;
import com.chengming.med.modules.doctorsettings.dto.WorkStatusRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 医生个人设置：资料与接诊状态。科室由管理端维护，此处只读。
 */
@Service
public class DoctorSettingsService {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^1\\d{10}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final DoctorSettingsRepository repository;
    private final AuditService auditService;

    public DoctorSettingsService(DoctorSettingsRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    public DoctorProfileView profile() {
        CurrentUser doctor = requireDoctor();
        DoctorProfileView view = repository.find(doctor.id());
        if (view == null) {
            throw AppException.notFound("医生资料不存在");
        }
        return view;
    }

    @Transactional
    public DoctorProfileView updateProfile(UpdateDoctorProfileRequest request) {
        CurrentUser doctor = requireDoctor();
        if (request == null) {
            throw AppException.badRequest("资料内容不能为空");
        }
        String realName = trim(request.realName());
        if (realName.length() < 2 || realName.length() > 64) {
            throw AppException.badRequest("姓名长度需在 2-64 个字符之间");
        }
        String title = trim(request.title());
        if (title.length() < 2 || title.length() > 64) {
            throw AppException.badRequest("职称长度需在 2-64 个字符之间");
        }
        String introduction = request.introduction() == null ? null : request.introduction().trim();
        if (introduction != null && introduction.length() > 500) {
            throw AppException.badRequest("简介不能超过 500 个字符");
        }
        String phone = trim(request.phone());
        if (!phone.isEmpty() && !PHONE_PATTERN.matcher(phone).matches()) {
            throw AppException.badRequest("手机号格式不正确");
        }
        if (!phone.isEmpty() && repository.phoneUsedByOther(phone, doctor.id())) {
            throw AppException.conflict("该手机号已被其他账号使用");
        }
        String email = trim(request.email());
        if (!email.isEmpty() && !EMAIL_PATTERN.matcher(email).matches()) {
            throw AppException.badRequest("邮箱格式不正确");
        }
        repository.updateProfile(doctor.id(), realName, title, introduction,
                phone.isEmpty() ? null : phone, email.isEmpty() ? null : email);
        auditService.record("doctor.profile.update", "doctor_profile", doctor.id(), null,
                "{\"realName\":\"" + escape(realName) + "\"}");
        return repository.find(doctor.id());
    }

    @Transactional
    public DoctorProfileView updateWorkStatus(WorkStatusRequest request) {
        CurrentUser doctor = requireDoctor();
        if (request == null || !Set.of("online", "offline").contains(request.status())) {
            throw AppException.badRequest("工作状态不合法");
        }
        repository.updateWorkStatus(doctor.id(), request.status());
        auditService.record("doctor.work_status.update", "doctor_profile", doctor.id(), null,
                "{\"workStatus\":\"" + request.status() + "\"}");
        return repository.find(doctor.id());
    }

    public List<DepartmentView> departments() {
        requireDoctor();
        return repository.departments();
    }

    private CurrentUser requireDoctor() {
        CurrentUser user = UserContext.require();
        if (!user.isDoctor()) {
            throw AppException.forbidden("仅医生可访问个人设置");
        }
        return user;
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
