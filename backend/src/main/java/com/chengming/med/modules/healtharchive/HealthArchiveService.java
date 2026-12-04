package com.chengming.med.modules.healtharchive;

import com.chengming.med.common.api.PageResult;
import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.auth.CurrentUser;
import com.chengming.med.common.auth.UserContext;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.healtharchive.dto.CreateHealthRecordRequest;
import com.chengming.med.modules.healtharchive.dto.HealthRecordView;
import com.chengming.med.modules.healtharchive.dto.MedicalRecordView;
import com.chengming.med.modules.healtharchive.dto.ReportView;
import com.chengming.med.modules.healtharchive.dto.TrendPoint;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 患者健康档案：健康指标、趋势、检查报告与已发布病历。
 */
@Service
public class HealthArchiveService {

    private static final Set<String> METRICS = Set.of(
            "blood_pressure", "blood_glucose", "weight", "temperature", "heart_rate", "other");

    private final HealthArchiveRepository repository;
    private final AuditService auditService;

    public HealthArchiveService(HealthArchiveRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    @Transactional
    public HealthRecordView addRecord(CreateHealthRecordRequest request) {
        CurrentUser user = requirePatient();
        if (request == null || request.metricType() == null || !METRICS.contains(request.metricType())) {
            throw AppException.badRequest("健康指标类型不合法");
        }
        BigDecimal value = request.valueNumeric();
        BigDecimal secondary = request.valueSecondary();
        if (value == null) {
            throw AppException.badRequest("请填写测量数值");
        }
        String type = request.metricType();
        validateValue(type, value, secondary);
        String unit = request.unit() == null || request.unit().isBlank() ? defaultUnit(type) : request.unit().trim();
        LocalDateTime measuredAt = request.measuredAt() == null ? LocalDateTime.now() : request.measuredAt();
        if (measuredAt.isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw AppException.badRequest("测量时间不能晚于当前时间");
        }
        String note = request.note() == null ? null : request.note().trim();
        if (note != null && note.length() > 255) {
            throw AppException.badRequest("备注不能超过 255 个字符");
        }
        boolean abnormal = isAbnormal(type, value, secondary);
        long id = repository.insertRecord(user.id(), type, value, secondary, unit, measuredAt, abnormal, note);
        auditService.record("health_record.create", "health_record", id, null,
                "{\"metric\":\"" + type + "\"}");
        return new HealthRecordView(id, type, value, secondary, unit, measuredAt, abnormal, note);
    }

    public PageResult<HealthRecordView> listRecords(String metricType, int page, int pageSize) {
        CurrentUser user = requirePatient();
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(pageSize, 100));
        return PageResult.of(
                repository.listRecords(user.id(), metricType, safePage, safeSize),
                repository.countRecords(user.id(), metricType),
                safePage, safeSize);
    }

    @Transactional
    public void deleteRecord(long id) {
        CurrentUser user = requirePatient();
        repository.deleteRecord(id, user.id());
        auditService.record("health_record.delete", "health_record", id, null, null);
    }

    public List<TrendPoint> trends(String metricType, int days) {
        CurrentUser user = requirePatient();
        if (metricType == null || !METRICS.contains(metricType)) {
            throw AppException.badRequest("健康指标类型不合法");
        }
        int safeDays = Math.max(1, Math.min(days, 365));
        return repository.trends(user.id(), metricType, safeDays);
    }

    public List<ReportView> reports() {
        CurrentUser user = requirePatient();
        return repository.listReports(user.id());
    }

    public ReportView report(long id) {
        CurrentUser user = requirePatient();
        ReportView report = repository.findReport(id, user.id());
        if (report == null) {
            throw AppException.notFound("检查报告不存在");
        }
        return report;
    }

    public List<MedicalRecordView> medicalRecords() {
        CurrentUser user = requirePatient();
        return repository.listMedicalRecords(user.id());
    }

    public MedicalRecordView medicalRecord(long id) {
        CurrentUser user = requirePatient();
        MedicalRecordView record = repository.findMedicalRecord(id, user.id());
        if (record == null) {
            throw AppException.notFound("病历不存在或尚未发布");
        }
        return record;
    }

    private void validateValue(String type, BigDecimal value, BigDecimal secondary) {
        switch (type) {
            case "blood_pressure" -> {
                if (secondary == null) {
                    throw AppException.badRequest("血压记录需要填写收缩压与舒张压");
                }
                inRange(value, 50, 300, "收缩压需在 50-300 mmHg 之间");
                inRange(secondary, 30, 200, "舒张压需在 30-200 mmHg 之间");
            }
            case "blood_glucose" -> inRange(value, 1, 40, "血糖需在 1-40 mmol/L 之间");
            case "weight" -> inRange(value, 2, 400, "体重需在 2-400 kg 之间");
            case "temperature" -> inRange(value, 30, 45, "体温需在 30-45 ℃ 之间");
            case "heart_rate" -> inRange(value, 20, 250, "心率需在 20-250 次/分之间");
            default -> {
                if (value.compareTo(BigDecimal.ZERO) < 0) {
                    throw AppException.badRequest("数值不能为负数");
                }
            }
        }
    }

    private void inRange(BigDecimal value, double min, double max, String message) {
        if (value.doubleValue() < min || value.doubleValue() > max) {
            throw AppException.badRequest(message);
        }
    }

    private boolean isAbnormal(String type, BigDecimal value, BigDecimal secondary) {
        double v = value.doubleValue();
        return switch (type) {
            case "blood_pressure" -> v >= 140 || v < 90
                    || secondary.doubleValue() >= 90 || secondary.doubleValue() < 60;
            case "blood_glucose" -> v < 3.9 || v > 7.8;
            case "temperature" -> v < 36.0 || v > 37.3;
            case "heart_rate" -> v < 60 || v > 100;
            default -> false;
        };
    }

    private String defaultUnit(String type) {
        return switch (type) {
            case "blood_pressure" -> "mmHg";
            case "blood_glucose" -> "mmol/L";
            case "weight" -> "kg";
            case "temperature" -> "℃";
            case "heart_rate" -> "次/分";
            default -> "";
        };
    }

    private CurrentUser requirePatient() {
        CurrentUser user = UserContext.require();
        if (!user.isPatient()) {
            throw AppException.forbidden("仅患者可访问健康档案");
        }
        return user;
    }
}
