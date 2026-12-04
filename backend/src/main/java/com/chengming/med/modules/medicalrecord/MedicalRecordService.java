package com.chengming.med.modules.medicalrecord;

import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.auth.CurrentUser;
import com.chengming.med.common.auth.UserContext;
import com.chengming.med.common.config.SystemConfigService;
import com.chengming.med.common.error.AppException;
import com.chengming.med.common.util.JsonUtil;
import com.chengming.med.modules.aigateway.AiCallRequest;
import com.chengming.med.modules.aigateway.AiCallResult;
import com.chengming.med.modules.aigateway.AiGatewayService;
import com.chengming.med.modules.consultation.ConsultationRepository;
import com.chengming.med.modules.consultation.ConsultationRow;
import com.chengming.med.modules.consultation.SymptomRow;
import com.chengming.med.modules.medicalrecord.dto.MedicalRecordRequest;
import com.chengming.med.modules.medicalrecord.dto.MedicalRecordView;
import com.chengming.med.modules.medicalrecord.dto.RecordDraft;
import com.chengming.med.modules.medicalrecord.dto.RecordHistoryView;
import com.chengming.med.modules.personal.NotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 医生病历：AI 草稿、编辑保存、发布回复与修改留痕。一问诊唯一一份病历。
 */
@Service
public class MedicalRecordService {

    private final MedicalRecordRepository repository;
    private final ConsultationRepository consultationRepository;
    private final AiGatewayService aiGateway;
    private final NotificationService notificationService;
    private final SystemConfigService configService;
    private final AuditService auditService;

    public MedicalRecordService(MedicalRecordRepository repository,
                                ConsultationRepository consultationRepository,
                                AiGatewayService aiGateway,
                                NotificationService notificationService,
                                SystemConfigService configService,
                                AuditService auditService) {
        this.repository = repository;
        this.consultationRepository = consultationRepository;
        this.aiGateway = aiGateway;
        this.notificationService = notificationService;
        this.configService = configService;
        this.auditService = auditService;
    }

    public MedicalRecordView getRecord(long consultationId) {
        CurrentUser doctor = requireDoctor();
        ConsultationRow consultation = requireAssigned(consultationId, doctor, false);
        MedicalRecordRow row = repository.findByConsultation(consultation.id());
        return row == null ? null : toView(row);
    }

    public RecordDraft draft(long consultationId) {
        CurrentUser doctor = requireDoctor();
        ConsultationRow consultation = requireAssigned(consultationId, doctor, true);
        SymptomRow symptom = consultationRepository.findSymptom(consultationId);
        Map<String, Object> context = new HashMap<>();
        context.put("chiefComplaint", consultation.chiefComplaint());
        context.put("symptomSummary", consultation.symptomSummary() == null
                ? (symptom == null ? "" : symptom.chiefComplaint()) : consultation.symptomSummary());
        context.put("aiAdvice", consultation.aiAdvice());
        context.put("analysis", consultation.aiAnalysis());
        context.put("duration", symptom == null ? null : symptom.durationText());
        context.put("accompanyingSymptoms", symptom == null ? null : symptom.accompanyingSymptoms());
        context.put("pastHistory", symptom == null ? null : symptom.pastHistory());
        String fallback = fallbackDraft(consultation);
        AiCallResult result = aiGateway.call(new AiCallRequest(
                "medical_record", "medical_record_draft", "consultation", consultationId,
                "请生成病历草稿，字段包括主诉、现病史、诊断意见、医嘱。", fallback, context));
        Map<String, Object> parsed = JsonUtil.readObject(result.content());
        boolean degraded = result.degraded() || parsed.isEmpty();
        return new RecordDraft(
                JsonUtil.string(parsed, "chiefComplaint", consultation.chiefComplaint()),
                JsonUtil.string(parsed, "presentIllness", consultation.symptomSummary()),
                JsonUtil.string(parsed, "diagnosisOpinion", "结合现有资料考虑相关疾病可能，具体诊断需结合查体与辅助检查。"),
                JsonUtil.string(parsed, "medicalAdvice", "注意休息，若症状加重请及时复诊。"),
                degraded);
    }

    @Transactional
    public MedicalRecordView save(long consultationId, MedicalRecordRequest request) {
        CurrentUser doctor = requireDoctor();
        ConsultationRow consultation = requireAssigned(consultationId, doctor, true);
        validate(request);
        boolean publish = "publish".equals(request.action());
        MedicalRecordRow existing = repository.findByConsultation(consultationId);
        if (existing != null && request.version() != null && request.version() != existing.version()) {
            throw AppException.conflict("病历已被修改，请刷新后重试");
        }
        if (existing != null && "published".equals(existing.status())) {
            throw AppException.conflict("病历已发布，不能直接修改");
        }

        long recordId;
        if (existing == null) {
            recordId = repository.insert(consultationId, consultation.patientId(), doctor.id(),
                    request.chiefComplaint().trim(), request.presentIllness().trim(),
                    request.diagnosisOpinion().trim(), request.medicalAdvice().trim(),
                    publish ? "published" : "draft", doctor.id());
            repository.insertHistory(recordId, doctor.id(), publish ? "创建并发布病历" : "创建病历草稿",
                    null, snapshot(request));
        } else {
            int updated = repository.update(existing.id(), existing.version(),
                    request.chiefComplaint().trim(), request.presentIllness().trim(),
                    request.diagnosisOpinion().trim(), request.medicalAdvice().trim(),
                    publish ? "published" : "draft", doctor.id());
            if (updated == 0) {
                throw AppException.conflict("病历状态已变化，请刷新后重试");
            }
            recordId = existing.id();
            repository.insertHistory(recordId, doctor.id(), publish ? "保存并发布病历" : "保存病历草稿",
                    snapshot(existing), snapshot(request));
        }

        if (publish) {
            int completed = consultationRepository.markCompleted(consultationId, doctor.id());
            if (completed == 0) {
                throw AppException.conflict("问诊单状态已变化，无法完成病历发布");
            }
            consultationRepository.insertStatusLog(consultationId, "processing", "completed",
                    doctor.id(), doctor.displayName(), "病历发布");
            notificationService.notifyUser(consultation.patientId(), "doctor_reply", "医生已完成回复",
                    "您的问诊已完成，病历已发布，可在健康档案中查看。", "consultation", consultationId);
            auditService.record("medical_record.publish", "medical_record", recordId,
                    null, "{\"status\":\"published\"}");
        } else {
            auditService.record("medical_record.save", "medical_record", recordId,
                    null, "{\"status\":\"draft\"}");
        }
        return toView(repository.findByConsultation(consultationId));
    }

    public List<RecordHistoryView> history(long consultationId) {
        CurrentUser doctor = requireDoctor();
        ConsultationRow consultation = requireAssigned(consultationId, doctor, false);
        MedicalRecordRow row = repository.findByConsultation(consultation.id());
        if (row == null) {
            return List.of();
        }
        return repository.history(row.id());
    }

    private ConsultationRow requireAssigned(long consultationId, CurrentUser doctor, boolean requireProcessing) {
        ConsultationRow row = consultationRepository.find(consultationId);
        if (row == null) {
            throw AppException.notFound("问诊单不存在");
        }
        if (row.doctorId() == null || row.doctorId() != doctor.id()) {
            throw AppException.forbidden("只能处理本人接诊的问诊");
        }
        if (requireProcessing && !"processing".equals(row.status())) {
            throw AppException.conflict("只有处理中的问诊可以编辑病历");
        }
        if (!requireProcessing && !Set.of("processing", "completed").contains(row.status())) {
            throw AppException.forbidden("该问诊当前不可查看病历");
        }
        return row;
    }

    private void validate(MedicalRecordRequest request) {
        if (request == null) {
            throw AppException.badRequest("病历内容不能为空");
        }
        if (request.action() != null && !Set.of("save", "publish").contains(request.action())) {
            throw AppException.badRequest("病历操作不合法");
        }
        requireText(request.chiefComplaint(), 2, 500, "主诉");
        requireText(request.presentIllness(), 10, 5000, "现病史");
        requireText(request.diagnosisOpinion(), 5, 2000, "诊断意见");
        requireText(request.medicalAdvice(), 5, 2000, "医嘱");
    }

    private void requireText(String value, int min, int max, String name) {
        if (value == null || value.trim().length() < min || value.trim().length() > max) {
            throw AppException.badRequest(name + "长度需在 " + min + "-" + max + " 个字符之间");
        }
    }

    private String fallbackDraft(ConsultationRow consultation) {
        String chief = escape(consultation.chiefComplaint());
        String summary = escape(consultation.symptomSummary() == null ? "症状描述见问诊记录" : consultation.symptomSummary());
        String advice = escape(consultation.aiAdvice() == null ? "注意休息，若症状加重请及时复诊" : consultation.aiAdvice());
        return "{\"chiefComplaint\":\"" + chief + "\",\"presentIllness\":\"" + summary
                + "\",\"diagnosisOpinion\":\"结合现有资料考虑相关疾病可能，具体诊断需结合查体与辅助检查。\","
                + "\"medicalAdvice\":\"" + advice + "；如症状加重请及时复诊。\"}";
    }

    private String snapshot(MedicalRecordRow row) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("chiefComplaint", row.chiefComplaint());
        map.put("presentIllness", row.presentIllness());
        map.put("diagnosisOpinion", row.diagnosisOpinion());
        map.put("medicalAdvice", row.medicalAdvice());
        map.put("status", row.status());
        return JsonUtil.write(map);
    }

    private String snapshot(MedicalRecordRequest request) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("chiefComplaint", request.chiefComplaint());
        map.put("presentIllness", request.presentIllness());
        map.put("diagnosisOpinion", request.diagnosisOpinion());
        map.put("medicalAdvice", request.medicalAdvice());
        return JsonUtil.write(map);
    }

    private MedicalRecordView toView(MedicalRecordRow row) {
        if (row == null) {
            return null;
        }
        return new MedicalRecordView(row.id(), row.consultationId(), row.patientId(), row.doctorId(),
                row.doctorName(), row.departmentName(), row.chiefComplaint(), row.presentIllness(),
                row.diagnosisOpinion(), row.medicalAdvice(), row.status(), row.publishedAt(),
                row.version(), row.createdAt(), row.updatedAt());
    }

    private CurrentUser requireDoctor() {
        CurrentUser user = UserContext.require();
        if (!user.isDoctor()) {
            throw AppException.forbidden("仅医生可编辑病历");
        }
        return user;
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
    }
}
