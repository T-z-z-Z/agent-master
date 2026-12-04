package com.chengming.med.modules.usermanagement;

import com.chengming.med.common.api.PageResult;
import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.auth.CurrentUser;
import com.chengming.med.common.auth.UserContext;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.auth.AuthService;
import com.chengming.med.modules.usermanagement.dto.AdminUserView;
import com.chengming.med.modules.usermanagement.dto.CreateStaffRequest;
import com.chengming.med.modules.usermanagement.dto.PasswordResetResult;
import com.chengming.med.modules.usermanagement.dto.UpdateUserStatusRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 管理端用户管理：患者/医生/管理员查询、医生与管理员创建、启停、重置密码与科室调整。
 */
@Service
public class AdminUserService {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_.@-]{3,64}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1\\d{10}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final String PASSWORD_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AdminUserRepository repository;
    private final AuthService authService;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public AdminUserService(AdminUserRepository repository,
                            AuthService authService,
                            PasswordEncoder passwordEncoder,
                            AuditService auditService) {
        this.repository = repository;
        this.authService = authService;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    public PageResult<AdminUserView> list(String role, String keyword, String status, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(pageSize, 100));
        List<AdminUserView> items = repository.page(role, keyword, status, safePage, safeSize);
        return PageResult.of(items, repository.count(role, keyword, status), safePage, safeSize);
    }

    public AdminUserView detail(long id) {
        AdminUserView view = repository.find(id);
        if (view == null) {
            throw AppException.notFound("用户不存在");
        }
        return view;
    }

    @Transactional
    public AdminUserView createStaff(CreateStaffRequest request) {
        CurrentUser admin = UserContext.require();
        if (request == null) {
            throw AppException.badRequest("账号信息不能为空");
        }
        String role = request.role() == null ? "" : request.role().trim();
        if (!Set.of("doctor", "admin").contains(role)) {
            throw AppException.badRequest("只能创建医生或管理员账号");
        }
        String username = trim(request.username());
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw AppException.badRequest("账号需为 3-64 位字母、数字或 _ . @ - 组合");
        }
        if (repository.usernameExists(username)) {
            throw AppException.conflict("该账号已存在");
        }
        authService.validatePassword(request.password());
        String realName = trim(request.realName());
        if (realName.length() < 2 || realName.length() > 64) {
            throw AppException.badRequest("姓名长度需在 2-64 个字符之间");
        }
        String phone = trim(request.phone());
        if (!phone.isEmpty() && !PHONE_PATTERN.matcher(phone).matches()) {
            throw AppException.badRequest("手机号格式不正确");
        }
        if (!phone.isEmpty() && repository.phoneExists(phone)) {
            throw AppException.conflict("该手机号已被使用");
        }
        String email = trim(request.email());
        if (!email.isEmpty() && !EMAIL_PATTERN.matcher(email).matches()) {
            throw AppException.badRequest("邮箱格式不正确");
        }

        String roleType = "doctor".equals(role) ? "doctor" : "admin";
        String roleCode = "doctor".equals(role) ? "doctor" : "admin_content";
        String title = trim(request.title());
        String introduction = request.introduction() == null ? null : request.introduction().trim();
        if ("doctor".equals(role)) {
            if (request.departmentId() == null || !repository.departmentExists(request.departmentId())) {
                throw AppException.badRequest("医生账号必须绑定有效科室");
            }
            if (title.length() < 2 || title.length() > 64) {
                throw AppException.badRequest("职称长度需在 2-64 个字符之间");
            }
            if (introduction != null && introduction.length() > 500) {
                throw AppException.badRequest("简介不能超过 500 个字符");
            }
        }

        long userId = repository.createStaff(username, passwordEncoder.encode(request.password()),
                roleType, realName, phone.isEmpty() ? null : phone, email.isEmpty() ? null : email);
        repository.assignRole(userId, roleCode);
        if ("doctor".equals(role)) {
            repository.insertDoctorProfile(userId, request.departmentId(), realName, title, introduction);
        }
        auditService.record("user.create", "sys_user", userId, null,
                "{\"role\":\"" + roleType + "\"}");
        return repository.find(userId);
    }

    @Transactional
    public AdminUserView updateStatus(long id, UpdateUserStatusRequest request) {
        CurrentUser admin = UserContext.require();
        if (request == null || !Set.of("active", "disabled").contains(request.status())) {
            throw AppException.badRequest("账号状态不合法");
        }
        AdminUserView target = detail(id);
        if ("deleted".equals(target.status())) {
            throw AppException.conflict("账号已注销，不能变更状态");
        }
        if (target.id() == admin.id()) {
            throw AppException.conflict("不能修改自己的账号状态");
        }
        if ("disabled".equals(request.status())) {
            if ("doctor".equals(target.roleType()) && repository.countProcessingByDoctor(id) > 0) {
                throw AppException.conflict("该医生仍有处理中问诊，暂不能禁用");
            }
            repository.updateStatus(id, "disabled");
            repository.revokeSessions(id, "disabled");
            if ("patient".equals(target.roleType())) {
                repository.closeActiveConsultations(id, "患者账号被禁用，问诊自动关闭");
            }
            auditService.record("user.disable", "sys_user", id,
                    "{\"status\":\"" + target.status() + "\"}", "{\"status\":\"disabled\"}");
        } else {
            if ("doctor".equals(target.roleType()) && target.departmentId() == null) {
                throw AppException.conflict("医生账号未绑定科室，不能启用");
            }
            repository.updateStatus(id, "active");
            auditService.record("user.enable", "sys_user", id,
                    "{\"status\":\"" + target.status() + "\"}", "{\"status\":\"active\"}");
        }
        return repository.find(id);
    }

    @Transactional
    public PasswordResetResult resetPassword(long id) {
        CurrentUser admin = UserContext.require();
        AdminUserView target = detail(id);
        if ("deleted".equals(target.status())) {
            throw AppException.conflict("账号已注销，不能重置密码");
        }
        if (target.id() == admin.id()) {
            throw AppException.conflict("请通过修改密码功能更新自己的密码");
        }
        String temporary = temporaryPassword();
        repository.updatePassword(id, passwordEncoder.encode(temporary));
        repository.revokeSessions(id, "password_reset");
        auditService.record("user.password.reset", "sys_user", id, null,
                "{\"sessions\":\"revoked\"}");
        return new PasswordResetResult(target.username(), temporary);
    }

    @Transactional
    public AdminUserView updateDepartment(long id, Long departmentId) {
        AdminUserView target = detail(id);
        if ("deleted".equals(target.status())) {
            throw AppException.conflict("账号已注销，不能调整科室");
        }
        if (!"doctor".equals(target.roleType())) {
            throw AppException.badRequest("只有医生账号可以绑定科室");
        }
        if (departmentId == null || !repository.departmentExists(departmentId)) {
            throw AppException.badRequest("请选择有效科室");
        }
        repository.updateDoctorDepartment(id, departmentId);
        auditService.record("user.department.update", "doctor_profile", id, null,
                "{\"departmentId\":" + departmentId + "}");
        return repository.find(id);
    }

    private String temporaryPassword() {
        StringBuilder builder = new StringBuilder("Tm");
        for (int i = 0; i < 8; i++) {
            builder.append(PASSWORD_CHARS.charAt(RANDOM.nextInt(PASSWORD_CHARS.length())));
        }
        return builder.toString();
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
