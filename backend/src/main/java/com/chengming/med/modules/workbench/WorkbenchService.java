package com.chengming.med.modules.workbench;

import com.chengming.med.common.api.PageResult;
import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.auth.CurrentUser;
import com.chengming.med.common.auth.UserContext;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.consultation.ConsultationRepository;
import com.chengming.med.modules.consultation.ConsultationRow;
import com.chengming.med.modules.consultation.ConsultationService;
import com.chengming.med.modules.consultation.dto.ConsultationDetail;
import com.chengming.med.modules.personal.NotificationService;
import com.chengming.med.modules.workbench.dto.WorkQueueItem;
import com.chengming.med.modules.workbench.dto.WorkbenchStats;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 医生工作台：本科室待处理池、本人处理中列表、接诊锁定与今日统计。
 */
@Service
public class WorkbenchService {

    private final WorkbenchRepository repository;
    private final ConsultationRepository consultationRepository;
    private final ConsultationService consultationService;
    private final NotificationService notificationService;
    private final AuditService auditService;

    public WorkbenchService(WorkbenchRepository repository,
                            ConsultationRepository consultationRepository,
                            ConsultationService consultationService,
                            NotificationService notificationService,
                            AuditService auditService) {
        this.repository = repository;
        this.consultationRepository = consultationRepository;
        this.consultationService = consultationService;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    public WorkbenchStats stats() {
        CurrentUser doctor = requireDoctor();
        return new WorkbenchStats(
                repository.countPending(doctor.departmentId()),
                repository.countHighRiskPending(doctor.departmentId()),
                repository.countProcessing(doctor.id()),
                repository.countTodayCompleted(doctor.id()),
                repository.countTodayAccepted(doctor.id())
        );
    }

    public PageResult<WorkQueueItem> pending(String risk, int page, int pageSize) {
        CurrentUser doctor = requireDoctor();
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(pageSize, 50));
        return PageResult.of(
                repository.pending(doctor.departmentId(), risk, safePage, safeSize),
                repository.countPendingFiltered(doctor.departmentId(), risk),
                safePage, safeSize);
    }

    public List<WorkQueueItem> processing() {
        CurrentUser doctor = requireDoctor();
        return repository.processing(doctor.id());
    }

    public ConsultationDetail detail(long id) {
        CurrentUser doctor = requireDoctor();
        return consultationService.getForDoctor(id, doctor);
    }

    @Transactional
    public ConsultationDetail accept(long id) {
        CurrentUser doctor = requireDoctor();
        if (!repository.isOnline(doctor.id())) {
            throw AppException.conflict("当前处于离线状态，请先在个人设置中切换为在线");
        }
        ConsultationRow row = consultationRepository.find(id);
        if (row == null) {
            throw AppException.notFound("问诊单不存在");
        }
        if (!"pending".equals(row.status())) {
            throw AppException.conflict("该问诊单已被接诊或状态已变化");
        }
        if (!doctor.departmentId().equals(row.departmentId())) {
            throw AppException.forbidden("只能接诊本科室待处理问诊");
        }
        int updated = repository.accept(id, doctor.id(), doctor.departmentId());
        if (updated == 0) {
            throw AppException.conflict("该问诊单刚刚被其他医生接诊，请刷新列表");
        }
        consultationRepository.insertStatusLog(id, "pending", "processing", doctor.id(),
                doctor.displayName(), "医生接诊");
        notificationService.notifyUser(row.patientId(), "system", "医生已接诊",
                doctor.displayName() + " 医生已接诊您的问诊，请留意后续回复。",
                "consultation", id);
        auditService.record("consultation.accept", "consultation", id,
                "{\"status\":\"pending\"}", "{\"status\":\"processing\"}");
        return consultationService.getForDoctor(id, doctor);
    }

    private CurrentUser requireDoctor() {
        CurrentUser user = UserContext.require();
        if (!user.isDoctor()) {
            throw AppException.forbidden("仅医生可访问工作台");
        }
        if (user.departmentId() == null) {
            throw AppException.forbidden("医生账号未绑定科室，无法接诊");
        }
        return user;
    }
}
