package com.chengming.med.service;

import com.chengming.med.domain.consultation.ConsultationRow;
import com.chengming.med.domain.consultation.SymptomRow;
import com.chengming.med.domain.diagnosis.SimilarCaseRow;
import com.chengming.med.dto.ai.AiCallRequest;
import com.chengming.med.dto.ai.AiCallResult;
import com.chengming.med.dto.diagnosis.DiagnosisView;
import com.chengming.med.dto.diagnosis.SimilarCaseView;
import com.chengming.med.dto.knowledge.KnowledgeSummary;
import com.chengming.med.exception.AppException;
import com.chengming.med.repository.ConsultationRepository;
import com.chengming.med.repository.DiagnosisRepository;
import com.chengming.med.security.CurrentUser;
import com.chengming.med.security.UserContext;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;


/**
 * 医生辅助诊断：AI 提示、相似病例与知识检索。仅供医生参考，不输出确诊结论。
 */
@Service
public class DiagnosisService {

    private final DiagnosisRepository repository;
    private final ConsultationRepository consultationRepository;
    private final KnowledgeService knowledgeService;
    private final AiGatewayService aiGateway;
    private final SystemConfigService configService;

    public DiagnosisService(DiagnosisRepository repository,
                            ConsultationRepository consultationRepository,
                            KnowledgeService knowledgeService,
                            AiGatewayService aiGateway,
                            SystemConfigService configService) {
        this.repository = repository;
        this.consultationRepository = consultationRepository;
        this.knowledgeService = knowledgeService;
        this.aiGateway = aiGateway;
        this.configService = configService;
    }

    public DiagnosisView diagnose(long consultationId) {
        CurrentUser doctor = requireDoctor();
        ConsultationRow row = consultationRepository.find(consultationId);
        if (row == null) {
            throw AppException.notFound("问诊单不存在");
        }
        if (!Set.of("processing", "completed").contains(row.status())) {
            throw AppException.conflict("请先接诊后再查看辅助诊断");
        }
        if (row.doctorId() == null || row.doctorId() != doctor.id()) {
            throw AppException.forbidden("只能查看本人接诊问诊的辅助诊断");
        }

        SymptomRow symptom = consultationRepository.findSymptom(consultationId);
        String symptoms = symptomText(row, symptom);
        List<SimilarCaseRow> cases = repository.storedSnapshots(consultationId);
        if (cases.isEmpty()) {
            cases = repository.searchCases(row.departmentId(), symptoms, 5);
            int rank = 1;
            for (SimilarCaseRow item : cases) {
                repository.saveSnapshot(consultationId, item.id(),
                        item.similarityScore(), rank++);
            }
        }

        Map<String, Object> context = new HashMap<>();
        context.put("symptoms", symptoms);
        context.put("chiefComplaint", row.chiefComplaint());
        context.put("riskLevel", row.riskLevel());
        AiCallResult aiResult = aiGateway.call(new AiCallRequest(
                "diagnosis", "diagnosis_support", "consultation", consultationId, symptoms,
                "演示模式：AI 辅助诊断暂不可用，请结合问诊摘要与相似病例自行判断。", context));

        List<KnowledgeSummary> knowledge;
        try {
            knowledge = knowledgeService.search(symptoms, null, 4);
        } catch (RuntimeException ex) {
            knowledge = List.of();
        }

        List<SimilarCaseView> caseViews = cases.stream()
                .map(item -> new SimilarCaseView(item.id(), item.caseNo(), item.patientAge(),
                        item.patientGender(), item.chiefComplaint(), item.keySymptoms(),
                        item.diagnosis(), item.similarityScore(), item.rank()))
                .toList();

        return new DiagnosisView(consultationId, aiResult.content(), aiResult.degraded(),
                caseViews, knowledge, configService.disclaimer());
    }

    private String symptomText(ConsultationRow row, SymptomRow symptom) {
        StringBuilder text = new StringBuilder();
        text.append(row.chiefComplaint() == null ? "" : row.chiefComplaint());
        if (symptom != null) {
            append(text, symptom.durationText());
            append(text, symptom.accompanyingSymptoms());
            append(text, symptom.pastHistory());
            append(text, symptom.allergyHistory());
            append(text, symptom.medicationHistory());
        }
        append(text, row.symptomSummary());
        append(text, row.aiAnalysis());
        return text.toString().trim();
    }

    private void append(StringBuilder builder, String value) {
        if (value != null && !value.isBlank()) {
            builder.append(' ').append(value);
        }
    }

    private CurrentUser requireDoctor() {
        CurrentUser user = UserContext.require();
        if (!user.isDoctor()) {
            throw AppException.forbidden("仅医生可使用辅助诊断");
        }
        return user;
    }
}
