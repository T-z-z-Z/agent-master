package com.chengming.med.modules.healthconsult;

import com.chengming.med.common.api.PageResult;
import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.auth.CurrentUser;
import com.chengming.med.common.auth.UserContext;
import com.chengming.med.common.config.SystemConfigService;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.aigateway.AiCallRequest;
import com.chengming.med.modules.aigateway.AiCallResult;
import com.chengming.med.modules.aigateway.AiGatewayService;
import com.chengming.med.modules.healthconsult.dto.HealthConsultRequest;
import com.chengming.med.modules.healthconsult.dto.HealthConsultView;
import com.chengming.med.modules.knowledge.KnowledgeService;
import com.chengming.med.modules.knowledge.dto.KnowledgeDetail;
import com.chengming.med.modules.knowledge.dto.KnowledgeSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 健康咨询：疾病问答、用药指导、检查报告解读。不进入医生工作台。
 */
@Service
public class HealthConsultationService {

    private static final Set<String> TYPES = Set.of("disease", "medication", "report");

    private final HealthConsultationRepository repository;
    private final KnowledgeService knowledgeService;
    private final AiGatewayService aiGateway;
    private final SystemConfigService configService;
    private final AuditService auditService;

    public HealthConsultationService(HealthConsultationRepository repository,
                                     KnowledgeService knowledgeService,
                                     AiGatewayService aiGateway,
                                     SystemConfigService configService,
                                     AuditService auditService) {
        this.repository = repository;
        this.knowledgeService = knowledgeService;
        this.aiGateway = aiGateway;
        this.configService = configService;
        this.auditService = auditService;
    }

    @Transactional
    public HealthConsultView ask(HealthConsultRequest request) {
        CurrentUser user = requirePatient();
        if (request == null || request.type() == null || !TYPES.contains(request.type())) {
            throw AppException.badRequest("咨询类型不合法");
        }
        String question = request.question() == null ? "" : request.question().trim();
        if (question.length() < 5 || question.length() > 1000) {
            throw AppException.badRequest("问题长度需在 5-1000 个字符之间");
        }

        ReportBrief report = null;
        if ("report".equals(request.type())) {
            if (request.reportId() == null) {
                throw AppException.badRequest("报告解读需要选择一份检查报告");
            }
            report = repository.findReport(request.reportId());
            if (report == null || report.patientId() != user.id()) {
                throw AppException.notFound("检查报告不存在");
            }
        }

        String answer;
        String sourceType;
        Long knowledgeId = null;
        Long modelCallId = null;
        boolean degraded = false;

        KnowledgeSummary hit = findKnowledge(question);
        if ("disease".equals(request.type()) && hit != null) {
            KnowledgeDetail detail = knowledgeService.getPublished(hit.id());
            answer = "根据知识库《" + detail.title() + "》：\n" + detail.summary()
                    + "\n\n" + excerpt(detail.content(), 800)
                    + "\n\n以上为科普内容，不构成诊疗建议。";
            sourceType = "knowledge";
            knowledgeId = detail.id();
        } else {
            Map<String, Object> context = new HashMap<>();
            context.put("question", question);
            context.put("reportType", report == null ? null : report.reportType());
            context.put("reportInterpretation", report == null ? null : report.interpretation());
            context.put("knowledgeSummary", hit == null ? null : hit.summary());
            String fallback = "演示模式：AI 服务暂时不可用。请记录症状变化，必要时前往正规医疗机构就诊。";
            AiCallResult result = aiGateway.call(new AiCallRequest(
                    "health_consultation", taskType(request.type()), "health_consultation", null,
                    question, fallback, context));
            answer = result.content();
            degraded = result.degraded();
            modelCallId = result.callLogId();
            sourceType = degraded ? "fallback" : "ai";
        }

        if (report != null && !degraded) {
            repository.saveReportInterpretation(report.id(), user.id(), answer);
        }

        long id = repository.insert(user.id(), request.type(), question, answer, sourceType,
                knowledgeId, report == null ? null : report.id(), modelCallId);
        auditService.record("health_consultation.create", "health_consultation", id, null,
                "{\"type\":\"" + request.type() + "\",\"source\":\"" + sourceType + "\"}");
        HealthConsultView stored = repository.find(id);
        return decorate(stored, degraded);
    }

    public PageResult<HealthConsultView> listMine(int page, int pageSize) {
        CurrentUser user = requirePatient();
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(pageSize, 50));
        List<HealthConsultView> items = repository.listByPatient(user.id(), safePage, safeSize).stream()
                .map(view -> decorate(view, "fallback".equals(view.sourceType())))
                .toList();
        return PageResult.of(items, repository.countByPatient(user.id()), safePage, safeSize);
    }

    public HealthConsultView getMine(long id) {
        CurrentUser user = requirePatient();
        HealthConsultView owned = repository.findOwned(id, user.id());
        if (owned == null) {
            throw AppException.notFound("咨询记录不存在");
        }
        return decorate(owned, "fallback".equals(owned.sourceType()));
    }

    private HealthConsultView decorate(HealthConsultView view, boolean degraded) {
        return new HealthConsultView(view.id(), view.type(), view.question(), view.answer(),
                view.sourceType(), view.knowledgeId(), view.reportId(), view.createdAt(),
                degraded, configService.disclaimer());
    }

    private KnowledgeSummary findKnowledge(String question) {
        try {
            List<KnowledgeSummary> results = knowledgeService.search(question, null, 1);
            return results.isEmpty() ? null : results.get(0);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private String taskType(String type) {
        return switch (type) {
            case "medication" -> "health_medication";
            case "report" -> "health_report";
            default -> "health_disease";
        };
    }

    private CurrentUser requirePatient() {
        CurrentUser user = UserContext.require();
        if (!user.isPatient()) {
            throw AppException.forbidden("仅患者可使用健康咨询");
        }
        return user;
    }

    private String excerpt(String content, int max) {
        if (content == null) {
            return "";
        }
        String normalized = content.replaceAll("\\s+", " ").trim();
        return normalized.length() <= max ? normalized : normalized.substring(0, max) + "…";
    }
}
