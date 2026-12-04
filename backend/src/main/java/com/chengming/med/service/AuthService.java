package com.chengming.med.service;

import com.chengming.med.domain.auth.AccountRow;
import com.chengming.med.domain.auth.SessionRow;
import com.chengming.med.dto.auth.ChangePasswordRequest;
import com.chengming.med.dto.auth.LoginRequest;
import com.chengming.med.dto.auth.LoginResponse;
import com.chengming.med.dto.auth.RegisterRequest;
import com.chengming.med.dto.auth.UserView;
import com.chengming.med.exception.AppException;
import com.chengming.med.repository.AuditRepository;
import com.chengming.med.repository.AuthRepository;
import com.chengming.med.security.CurrentUser;
import com.chengming.med.security.TokenAuthenticator;
import com.chengming.med.security.UserContext;
import com.chengming.med.util.HashUtil;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;


/**
 * 认证与会话业务：登录、注册、退出、改密、令牌校验。
 */
@Service
public class AuthService implements TokenAuthenticator {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_.@-]{3,64}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1\\d{10}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final AuthRepository authRepository;
    private final AuditRepository auditRepository;
    private final PasswordEncoder passwordEncoder;
    private final int sessionDays;

    public AuthService(AuthRepository authRepository,
                       AuditRepository auditRepository,
                       PasswordEncoder passwordEncoder,
                       @Value("${app.auth.session-days:7}") int sessionDays) {
        this.authRepository = authRepository;
        this.auditRepository = auditRepository;
        this.passwordEncoder = passwordEncoder;
        this.sessionDays = sessionDays;
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        if (request == null || isBlank(request.username()) || isBlank(request.password())) {
            throw AppException.badRequest("请输入账号和密码");
        }
        AccountRow account = authRepository.findByUsername(request.username().trim());
        if (account == null || !passwordEncoder.matches(request.password(), account.passwordHash())) {
            throw AppException.unauthorized("账号或密码不正确");
        }
        if ("disabled".equals(account.status())) {
            throw AppException.unauthorized("账号已被禁用，请联系管理员");
        }
        if ("deleted".equals(account.status())) {
            throw AppException.unauthorized("账号已注销，无法登录");
        }
        if ("doctor".equals(account.roleType()) && account.departmentId() == null) {
            throw AppException.forbidden("医生账号尚未绑定科室，无法登录接诊");
        }

        String token = HashUtil.newToken();
        LocalDateTime issuedAt = LocalDateTime.now();
        LocalDateTime expiresAt = issuedAt.plusDays(sessionDays);
        HttpServletRequest http = currentRequest();
        authRepository.createSession(authRepository.newSessionId(), account.id(), HashUtil.sha256(token),
                issuedAt, expiresAt,
                http == null ? null : http.getRemoteAddr(),
                http == null ? null : truncate(http.getHeader("User-Agent"), 255));
        authRepository.updateLastLogin(account.id());

        auditRepository.insert(account.id(), account.displayName(), "auth.login", "sys_user", account.id(),
                null, "{\"result\":\"success\"}", "success",
                http == null ? null : http.getRemoteAddr(),
                http == null ? null : truncate(http.getHeader("User-Agent"), 255));

        return new LoginResponse(token, expiresAt, toView(account, authRepository.permissions(account.id())));
    }

    @Transactional
    public UserView register(RegisterRequest request) {
        if (request == null) {
            throw AppException.badRequest("注册信息不能为空");
        }
        String username = trim(request.username());
        String displayName = trim(request.displayName());
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw AppException.badRequest("账号需为 3-64 位字母、数字或 _ . @ - 组合");
        }
        validatePassword(request.password());
        if (displayName.length() < 2 || displayName.length() > 64) {
            throw AppException.badRequest("昵称长度需在 2-64 个字符之间");
        }
        String phone = trim(request.phone());
        if (!phone.isEmpty() && !PHONE_PATTERN.matcher(phone).matches()) {
            throw AppException.badRequest("手机号格式不正确");
        }
        String email = trim(request.email());
        if (!email.isEmpty() && !EMAIL_PATTERN.matcher(email).matches()) {
            throw AppException.badRequest("邮箱格式不正确");
        }
        if (authRepository.usernameExists(username)) {
            throw AppException.conflict("该账号已被注册");
        }
        if (authRepository.phoneExists(phone)) {
            throw AppException.conflict("该手机号已被注册");
        }

        long userId = authRepository.createPatient(username, passwordEncoder.encode(request.password()),
                displayName, phone.isEmpty() ? null : phone, email.isEmpty() ? null : email);
        auditRepository.insert(userId, displayName, "auth.register", "sys_user", userId,
                null, "{\"role\":\"patient\"}", "success", null, null);
        AccountRow account = authRepository.findById(userId);
        return toView(account, Set.of("consultation.use", "knowledge.read_published", "profile.self.manage"));
    }

    public void logout(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        CurrentUser user = UserContext.get();
        authRepository.revokeSession(HashUtil.sha256(token), "logout");
        if (user != null) {
            auditRepository.insert(user.id(), user.displayName(), "auth.logout", "sys_user", user.id(),
                    null, null, "success", user.ip(), user.userAgent());
        }
    }

    public UserView me() {
        CurrentUser current = UserContext.require();
        AccountRow account = authRepository.findById(current.id());
        if (account == null) {
            throw AppException.unauthorized("账号不存在或已删除");
        }
        return toView(account, current.permissions());
    }

    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        CurrentUser current = UserContext.require();
        if (request == null || isBlank(request.oldPassword()) || isBlank(request.newPassword())) {
            throw AppException.badRequest("请填写原密码与新密码");
        }
        AccountRow account = authRepository.findById(current.id());
        if (account == null) {
            throw AppException.unauthorized("账号不存在");
        }
        if (!passwordEncoder.matches(request.oldPassword(), account.passwordHash())) {
            throw AppException.badRequest("原密码不正确");
        }
        validatePassword(request.newPassword());
        if (passwordEncoder.matches(request.newPassword(), account.passwordHash())) {
            throw AppException.badRequest("新密码不能与原密码相同");
        }
        authRepository.updatePassword(current.id(), passwordEncoder.encode(request.newPassword()));
        authRepository.revokeAllSessions(current.id(), "password_changed");
        auditRepository.insert(current.id(), current.displayName(), "auth.password.change", "sys_user",
                current.id(), null, "{\"sessions\":\"revoked\"}", "success", current.ip(), current.userAgent());
    }

    @Override
    public CurrentUser authenticate(String token) {
        SessionRow session = authRepository.findSession(HashUtil.sha256(token));
        if (session == null || session.revokedAt() != null) {
            throw AppException.unauthorized("登录状态已失效，请重新登录");
        }
        if (session.expiresAt() == null || session.expiresAt().isBefore(LocalDateTime.now())) {
            throw AppException.unauthorized("登录已过期，请重新登录");
        }
        AccountRow account = session.account();
        if (!"active".equals(account.status())) {
            throw AppException.unauthorized("账号状态异常，请联系管理员");
        }
        HttpServletRequest http = currentRequest();
        return new CurrentUser(
                account.id(), account.username(), account.roleType(), account.displayName(),
                account.departmentId(), account.departmentName(),
                authRepository.permissions(account.id()),
                http == null ? null : http.getRemoteAddr(),
                http == null ? null : truncate(http.getHeader("User-Agent"), 255)
        );
    }

    public void validatePassword(String password) {
        if (password == null || password.length() < 8 || password.length() > 64) {
            throw AppException.badRequest("密码长度需在 8-64 个字符之间");
        }
        boolean hasLetter = password.chars().anyMatch(Character::isLetter);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        if (!hasLetter || !hasDigit) {
            throw AppException.badRequest("密码必须同时包含字母和数字");
        }
    }

    private UserView toView(AccountRow account, Set<String> permissions) {
        return new UserView(account.id(), account.username(), account.displayName(), account.roleType(),
                account.phone(), account.email(), account.status(), account.departmentId(),
                account.departmentName(), permissions);
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    private HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest();
        }
        return null;
    }
}
