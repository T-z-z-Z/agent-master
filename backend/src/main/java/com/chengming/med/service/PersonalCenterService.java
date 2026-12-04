package com.chengming.med.service;

import com.chengming.med.common.response.PageResult;
import com.chengming.med.domain.personal.FavoriteTarget;
import com.chengming.med.dto.personal.CancelAccountRequest;
import com.chengming.med.dto.personal.FavoriteRequest;
import com.chengming.med.dto.personal.FavoriteView;
import com.chengming.med.dto.personal.NotificationView;
import com.chengming.med.dto.personal.PersonalSummary;
import com.chengming.med.exception.AppException;
import com.chengming.med.repository.PersonalCenterRepository;
import com.chengming.med.security.CurrentUser;
import com.chengming.med.security.UserContext;
import java.util.List;
import java.util.Set;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


/**
 * 个人中心：收藏、通知、隐私与注销。注销后历史数据保留但账号资料脱敏。
 */
@Service
public class PersonalCenterService {

    private static final Set<String> TARGET_TYPES = Set.of("knowledge", "health_consultation", "medical_record");

    private final PersonalCenterRepository repository;
    private final NotificationService notificationService;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public PersonalCenterService(PersonalCenterRepository repository,
                                 NotificationService notificationService,
                                 PasswordEncoder passwordEncoder,
                                 AuditService auditService) {
        this.repository = repository;
        this.notificationService = notificationService;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    public List<FavoriteView> favorites(String targetType) {
        CurrentUser user = requirePatient();
        return repository.favorites(user.id(), targetType).stream()
                .map(row -> {
                    FavoriteTarget target = repository.favoriteTarget(user.id(), row.targetType(), row.targetId());
                    return new FavoriteView(row.id(), row.targetType(), row.targetId(),
                            target == null ? "内容已删除" : target.title(),
                            target == null ? "" : target.subtitle(),
                            target == null ? "deleted" : target.status(),
                            target != null && target.available(),
                            row.createdAt());
                })
                .toList();
    }

    @Transactional
    public FavoriteView addFavorite(FavoriteRequest request) {
        CurrentUser user = requirePatient();
        if (request == null || request.targetType() == null || !TARGET_TYPES.contains(request.targetType())
                || request.targetId() == null) {
            throw AppException.badRequest("收藏对象不合法");
        }
        FavoriteTarget target = repository.favoriteTarget(user.id(), request.targetType(), request.targetId());
        if (target == null) {
            throw AppException.notFound("收藏对象不存在");
        }
        if (!target.available()) {
            throw AppException.conflict("该内容当前不可收藏");
        }
        if (repository.favoriteExists(user.id(), request.targetType(), request.targetId())) {
            throw AppException.conflict("该内容已收藏");
        }
        long id = repository.insertFavorite(user.id(), request.targetType(), request.targetId());
        auditService.record("favorite.add", request.targetType(), request.targetId(), null, null);
        return new FavoriteView(id, request.targetType(), request.targetId(), target.title(),
                target.subtitle(), target.status(), true, java.time.LocalDateTime.now());
    }

    public void removeFavorite(long id) {
        CurrentUser user = requirePatient();
        int deleted = repository.deleteFavorite(id, user.id());
        if (deleted == 0) {
            throw AppException.notFound("收藏记录不存在");
        }
        auditService.record("favorite.remove", "favorite", id, null, null);
    }

    public PageResult<NotificationView> notifications(boolean unreadOnly, int page, int pageSize) {
        CurrentUser user = requirePatient();
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(pageSize, 50));
        List<NotificationView> items = notificationService.list(user.id(), unreadOnly, safePage, safeSize);
        return PageResult.of(items, notificationService.count(user.id(), unreadOnly), safePage, safeSize);
    }

    public void markRead(long id) {
        CurrentUser user = requirePatient();
        notificationService.markRead(id, user.id());
    }

    public void markAllRead() {
        CurrentUser user = requirePatient();
        notificationService.markAllRead(user.id());
    }

    public PersonalSummary summary() {
        CurrentUser user = requirePatient();
        return new PersonalSummary(
                repository.countConsultations(user.id()),
                repository.countHealthRecords(user.id()),
                repository.countReports(user.id()),
                repository.favoriteCount(user.id()),
                notificationService.count(user.id(), true)
        );
    }

    @Transactional
    public void cancelAccount(CancelAccountRequest request) {
        CurrentUser user = requirePatient();
        if (request == null || request.password() == null || request.password().isBlank()) {
            throw AppException.badRequest("注销账号需要输入登录密码");
        }
        String hash = repository.passwordHash(user.id());
        if (hash == null || !passwordEncoder.matches(request.password(), hash)) {
            throw AppException.badRequest("密码不正确");
        }
        if (repository.countBlockingConsultations(user.id()) > 0) {
            throw AppException.conflict("仍有待处理或处理中的问诊，暂不能注销");
        }
        if (request.confirmation() == null || !"注销账号".equals(request.confirmation().trim())) {
            throw AppException.badRequest("请输入“注销账号”以确认");
        }
        repository.anonymizeAndDisable(user.id());
        repository.revokeSessions(user.id());
        auditService.record("account.cancel", "sys_user", user.id(), null,
                "{\"status\":\"deleted\"}");
    }

    private CurrentUser requirePatient() {
        CurrentUser user = UserContext.require();
        if (!user.isPatient()) {
            throw AppException.forbidden("仅患者可使用个人中心");
        }
        return user;
    }
}
