package com.chengming.med.service;

import com.chengming.med.common.response.PageResult;
import com.chengming.med.domain.consultation.ConsultationRow;
import com.chengming.med.domain.consultation.ConsultationStateMachine;
import com.chengming.med.domain.consultation.DepartmentRow;
import com.chengming.med.domain.consultation.MessageRow;
import com.chengming.med.domain.consultation.PatientHealthBasics;
import com.chengming.med.domain.consultation.RedFlagDetector;
import com.chengming.med.domain.consultation.SymptomRow;
import com.chengming.med.dto.ai.AiCallRequest;
import com.chengming.med.dto.ai.AiCallResult;
import com.chengming.med.dto.consultation.AnalysisView;
import com.chengming.med.dto.consultation.ConsultationDetail;
import com.chengming.med.dto.consultation.ConsultationView;
import com.chengming.med.dto.consultation.CreateConsultationRequest;
import com.chengming.med.dto.consultation.MessageView;
import com.chengming.med.dto.consultation.SendMessageResponse;
import com.chengming.med.dto.consultation.SubmitConsultationRequest;
import com.chengming.med.dto.consultation.SymptomView;
import com.chengming.med.exception.AppException;
import com.chengming.med.repository.ConsultationRepository;
import com.chengming.med.security.CurrentUser;
import com.chengming.med.security.UserContext;
import com.chengming.med.util.JsonUtil;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


/**
 * 患者智能问诊主链路：会话、多轮对话、症状槽位、红旗拦截、分析、提交与撤回。
 */
@Service
public class ConsultationService {

    private static final Pattern DURATION_PATTERN = Pattern.compile("(\\d{1,3})\\s*(分钟|小时|天|周|个月|月|年)");
    private static final Pattern TEMPERATURE_PATTERN = Pattern.compile("(3[5-9](?:\\.\\d)?|4[0-2](?:\\.\\d)?)\\s*(?:度|℃)");
    private static final Set<String> ACCOMPANYING = Set.of(
            "咳嗽", "发热", "咽痛", "流涕", "鼻塞", "头痛", "乏力", "恶心", "呕吐", "腹泻",
            "胸闷", "心悸", "瘙痒", "皮疹", "头晕", "腹痛");
    private static final List<String> ACTIVE_STATUSES = List.of("draft", "in_progress");

    private final ConsultationRepository repository;
    private final AiGatewayService aiGateway;
    private final SystemConfigService configService;
    private final RedFlagDetector redFlagDetector;
    private final AuditService auditService;

    public ConsultationService(ConsultationRepository repository,
                               AiGatewayService aiGateway,
                               SystemConfigService configService,
                               RedFlagDetector redFlagDetector,
                               AuditService auditService) {
        this.repository = repository;
        this.aiGateway = aiGateway;
        this.configService = configService;
        this.redFlagDetector = redFlagDetector;
        this.auditService = auditService;
    }

    @Transactional
    public ConsultationDetail create(CreateConsultationRequest request) {
        CurrentUser user = requirePatient();
        String chiefComplaint = request == null ? null : trim(request.chiefComplaint());
        if (chiefComplaint.length() < 2 || chiefComplaint.length() > 255) {
            throw AppException.badRequest("请用 2-255 个字符描述本次主要不适");
        }
        int dailyLimit = configService.getInt("consultation.daily_limit", 20);
        if (repository.countTodayByPatient(user.id()) >= dailyLimit) {
            throw AppException.conflict("今日问诊次数已达上限（" + dailyLimit + " 次），请明天再试或查看历史记录");
        }

        PatientHealthBasics basics = repository.findPatientHealthBasics(user.id());
        String consultationNo = generateNo();
        long id = repository.insertConsultation(consultationNo, user.id(), chiefComplaint);
        repository.insertSymptom(id, chiefComplaint, basics.pastMedicalHistory(), basics.allergyHistory());
        String greeting = "您好，我是澄明智能问诊助手。请尽量描述症状的部位、持续时间和变化。"
                + (basics.pastMedicalHistory() == null ? "" : "已为您带入既往史，可在问诊中补充修正。")
                + " AI 内容仅供参考，不能替代医生面诊。";
        repository.insertMessage(id, "ai", null, "text", greeting, 1);
        repository.insertStatusLog(id, null, "draft", user.id(), user.displayName(), "创建问诊");
        auditService.record("consultation.create", "consultation", id, null,
                "{\"status\":\"draft\"}");
        return detailForPatient(repository.find(id));
    }

    @Transactional
    public SendMessageResponse sendMessage(long id, String content) {
        CurrentUser user = requirePatient();
        ConsultationRow row = requireOwned(id, user);
        if (!ACTIVE_STATUSES.contains(row.status())) {
            throw AppException.conflict("当前问诊单不能继续对话");
        }
        String text = trim(content);
        if (text.length() < 1 || text.length() > 1000) {
            throw AppException.badRequest("消息长度需在 1-1000 个字符之间");
        }
        int maxRounds = maxRounds();
        int previousPatientMessages = repository.countMessagesBySender(id, "patient");
        if (previousPatientMessages >= maxRounds) {
            throw AppException.conflict("本次问诊已达 " + maxRounds + " 轮上限，请生成分析并提交医生复核");
        }

        repository.insertMessage(id, "patient", user.id(), "text", text, repository.nextSequence(id));
        if ("draft".equals(row.status())) {
            repository.markInProgress(id);
            repository.insertStatusLog(id, "draft", "in_progress", user.id(), user.displayName(), "患者开始对话");
        }

        SymptomRow symptom = repository.findSymptom(id);
        SymptomRow merged = mergeSymptom(symptom, text);
        repository.updateSymptom(id, merged.durationText(), merged.severity(), merged.temperatureC(),
                merged.accompanyingSymptoms(), merged.pastHistory(), merged.allergyHistory(),
                merged.medicationHistory(), merged.symptomCategory(), slotJson(merged));

        String allPatientText = allPatientText(id);
        boolean redFlag = redFlagDetector.containsRedFlag(allPatientText);
        boolean degraded = false;
        String reply;
        if (redFlag) {
            repository.updateRisk(id, "high", "立即就医");
            reply = "您描述的情况包含需要警惕的急症信号（"
                    + String.join("、", redFlagDetector.matches(allPatientText))
                    + "）。请立即拨打 120 或前往最近医院急诊科，不要等待线上回复。";
            repository.insertMessage(id, "ai", null, "text", reply, repository.nextSequence(id));
        } else {
            Map<String, Object> context = contextFor(row, merged, previousPatientMessages + 1, false);
            context.put("conversationHistory", conversationHistory(id));
            AiCallResult result = aiGateway.call(new AiCallRequest(
                    "consultation", "consultation_chat", "consultation", id, text,
                    "演示模式：AI 服务暂时不可用，请继续描述症状，或直接生成分析并提交医生复核。",
                    context));
            degraded = result.degraded();
            reply = result.content();
            repository.insertMessage(id, "ai", null, "text", reply, repository.nextSequence(id));
        }
        return new SendMessageResponse(detailForPatient(repository.find(id)), degraded);
    }

    @Transactional
    public AnalysisView analyze(long id) {
        CurrentUser user = requirePatient();
        ConsultationRow row = requireOwned(id, user);
        if (!ACTIVE_STATUSES.contains(row.status())) {
            throw AppException.conflict("当前问诊单不能生成分析");
        }
        SymptomRow symptom = repository.findSymptom(id);
        int patientMessages = repository.countMessagesBySender(id, "patient");
        boolean redFlag = redFlagDetector.containsRedFlag(allPatientText(id)) || "high".equals(row.riskLevel());
        List<String> missing = missingForSubmit(symptom, patientMessages, redFlag);
        if (!redFlag && !missing.isEmpty()) {
            throw AppException.conflict("信息尚不完整：" + String.join("；", missing));
        }

        Map<String, Object> context = contextFor(row, symptom, patientMessages, redFlag);
        AiCallResult result = aiGateway.call(new AiCallRequest(
                "consultation", "consultation_analysis", "consultation", id,
                "请基于以下问诊信息生成结构化症状分析与就诊建议。",
                fallbackAnalysis(symptom, redFlag), context));

        Map<String, Object> parsed = JsonUtil.readObject(result.content());
        boolean degraded = result.degraded() || parsed.isEmpty();
        String summary = JsonUtil.string(parsed, "summary", symptomSummary(symptom));
        String analysis = JsonUtil.string(parsed, "analysis", "当前信息不足以给出确诊结论，建议结合线下评估。");
        String advice = JsonUtil.string(parsed, "advice", "注意休息，若症状加重请及时线下就医。");
        String urgency = JsonUtil.string(parsed, "urgency", redFlag ? "立即就医" : "2-3 天内门诊");
        String riskLevel = JsonUtil.string(parsed, "riskLevel", redFlag ? "high" : "low");
        String category = JsonUtil.string(parsed, "symptomCategory", symptom == null ? "其他" : symptom.symptomCategory());
        if (redFlag) {
            riskLevel = "high";
            urgency = "立即就医";
        }
        String departmentCode = JsonUtil.string(parsed, "suggestedDepartmentCode", "general");
        DepartmentRow department = repository.findDepartmentByCode(departmentCode);
        if (department == null) {
            department = repository.findDepartmentByCode("general");
        }

        SymptomRow updated = new SymptomRow(id, symptom.chiefComplaint(), symptom.durationText(),
                symptom.severity(), symptom.temperatureC(), symptom.accompanyingSymptoms(),
                symptom.pastHistory(), symptom.allergyHistory(), symptom.medicationHistory(),
                category, symptom.durationFilled(), symptom.accompanyingFilled(), symptom.pastHistoryFilled());
        repository.updateAnalysis(id, summary, analysis, advice, urgency, riskLevel, category,
                department == null ? null : department.id(), slotJson(updated));

        String summaryMessage = "症状摘要：" + summary + "\n\n分析：" + analysis + "\n\n建议：" + advice;
        repository.insertMessage(id, "ai", null, "summary", summaryMessage, repository.nextSequence(id));
        auditService.record("consultation.analyze", "consultation", id, null,
                "{\"riskLevel\":\"" + riskLevel + "\"}");

        return new AnalysisView(summary, analysis, advice,
                department == null ? null : department.id(), department == null ? null : department.name(),
                urgency, riskLevel, category,
                JsonUtil.stringList(parsed, "careAdvice"),
                JsonUtil.stringList(parsed, "visitSignals"),
                degraded, configService.disclaimer());
    }

    @Transactional
    public ConsultationDetail submit(long id, SubmitConsultationRequest request) {
        CurrentUser user = requirePatient();
        ConsultationRow row = requireOwned(id, user);
        if (!"in_progress".equals(row.status())) {
            throw AppException.conflict("只有进行中的问诊可以提交医生复核");
        }
        SymptomRow symptom = repository.findSymptom(id);
        int patientMessages = repository.countMessagesBySender(id, "patient");
        boolean redFlag = "high".equals(row.riskLevel()) || redFlagDetector.containsRedFlag(allPatientText(id));
        List<String> missing = missingForSubmit(symptom, patientMessages, redFlag);
        if (!redFlag) {
            if (row.aiAnalysis() == null || row.aiAnalysis().isBlank()) {
                missing.add("请先生成症状分析");
            }
            if (!missing.isEmpty()) {
                throw AppException.conflict("暂不能提交：" + String.join("；", missing));
            }
        }

        Long departmentId = request == null ? null : request.departmentId();
        if (departmentId == null) {
            departmentId = row.suggestedDepartmentId();
        }
        DepartmentRow department = departmentId == null ? null : repository.findActiveDepartment(departmentId);
        if (department == null) {
            throw AppException.badRequest("请选择有效的接诊科室");
        }

        ConsultationStateMachine.require(row.status(), "pending");
        int updated = repository.markSubmitted(id, row.version(), department.id());
        if (updated == 0) {
            throw AppException.conflict("问诊单状态已变化，请刷新后重试");
        }
        repository.insertStatusLog(id, "in_progress", "pending", user.id(), user.displayName(),
                "提交至" + department.name());
        auditService.record("consultation.submit", "consultation", id,
                "{\"status\":\"in_progress\"}", "{\"status\":\"pending\",\"department\":\""
                        + escape(department.name()) + "\"}");
        return detailForPatient(repository.find(id));
    }

    @Transactional
    public ConsultationDetail withdraw(long id) {
        CurrentUser user = requirePatient();
        ConsultationRow row = requireOwned(id, user);
        ConsultationStateMachine.require(row.status(), "closed");
        int updated = repository.markClosed(id, "患者撤回");
        if (updated == 0) {
            throw AppException.conflict("只有待处理问诊可以撤回");
        }
        repository.insertStatusLog(id, "pending", "closed", user.id(), user.displayName(), "患者撤回");
        auditService.record("consultation.withdraw", "consultation", id,
                "{\"status\":\"pending\"}", "{\"status\":\"closed\"}");
        return detailForPatient(repository.find(id));
    }

    public PageResult<ConsultationView> listMine(String status, int page, int pageSize) {
        CurrentUser user = requirePatient();
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(pageSize, 50));
        List<ConsultationView> items = repository.listByPatient(user.id(), status, safePage, safeSize)
                .stream().map(this::toView).toList();
        long total = repository.countByPatient(user.id(), status);
        return PageResult.of(items, total, safePage, safeSize);
    }

    public ConsultationDetail getMine(long id) {
        CurrentUser user = requirePatient();
        return detailForPatient(requireOwned(id, user));
    }

    /**
     * 医生查看知识/问诊摘要。待处理单只返回摘要，完整对话仅接诊医生可见。
     */
    public ConsultationDetail getForDoctor(long id, CurrentUser doctor) {
        ConsultationRow row = repository.find(id);
        if (row == null) {
            throw AppException.notFound("问诊单不存在");
        }
        boolean fullAccess;
        if ("pending".equals(row.status())) {
            if (doctor.departmentId() == null || !doctor.departmentId().equals(row.departmentId())) {
                throw AppException.forbidden("只能查看本科室待处理问诊");
            }
            fullAccess = false;
        } else if (Set.of("processing", "completed", "closed").contains(row.status())) {
            if (row.doctorId() == null || row.doctorId() != doctor.id()) {
                throw AppException.forbidden("只能查看本人接诊的问诊");
            }
            fullAccess = true;
        } else {
            throw AppException.forbidden("该问诊单当前不可查看");
        }
        return detail(row, fullAccess);
    }

    private ConsultationDetail detailForPatient(ConsultationRow row) {
        if (row == null) {
            throw AppException.notFound("问诊单不存在");
        }
        return detail(row, true);
    }

    private ConsultationDetail detail(ConsultationRow row, boolean includeMessages) {
        List<MessageRow> rawMessages = includeMessages ? repository.listMessages(row.id()) : List.of();
        List<MessageView> messages = rawMessages.stream()
                .map(m -> new MessageView(m.id(), m.senderType(), m.messageType(), m.content(),
                        m.sequenceNo(), m.createdAt()))
                .toList();
        SymptomRow symptom = repository.findSymptom(row.id());
        int patientMessages = repository.countMessagesBySender(row.id(), "patient");
        boolean redFlag = "high".equals(row.riskLevel());
        List<String> slotMissing = missingForSubmit(symptom, patientMessages, redFlag);
        boolean analysisMissing = row.aiAnalysis() == null || row.aiAnalysis().isBlank();
        boolean active = ACTIVE_STATUSES.contains(row.status());
        boolean canAnalyze = active && (redFlag || slotMissing.isEmpty());
        boolean canSubmit = "in_progress".equals(row.status())
                && (redFlag || (slotMissing.isEmpty() && !analysisMissing));
        List<String> missingForSubmit = new ArrayList<>(slotMissing);
        if (analysisMissing && active) {
            missingForSubmit.add("请先生成症状分析");
        }
        return new ConsultationDetail(toView(row), messages, symptom == null ? null : toSymptomView(symptom),
                patientMessages, maxRounds(), canAnalyze, canSubmit, missingForSubmit);
    }

    private ConsultationView toView(ConsultationRow row) {
        return new ConsultationView(row.id(), row.consultationNo(), row.status(), row.riskLevel(),
                row.chiefComplaint(), row.symptomSummary(), row.aiAnalysis(), row.aiAdvice(), row.urgency(),
                row.symptomCategory(), row.suggestedDepartmentId(), row.suggestedDepartmentName(),
                row.departmentId(), row.departmentName(), row.doctorId(), row.doctorName(),
                "high".equals(row.riskLevel()), row.closeReason(), row.createdAt(), row.submittedAt(),
                row.acceptedAt(), row.completedAt(), configService.disclaimer());
    }

    private SymptomView toSymptomView(SymptomRow symptom) {
        int filled = 0;
        if (notBlank(symptom.durationText())) filled++;
        if (notBlank(symptom.severity())) filled++;
        if (notBlank(symptom.accompanyingSymptoms())) filled++;
        if (notBlank(symptom.pastHistory())) filled++;
        if (notBlank(symptom.allergyHistory())) filled++;
        if (notBlank(symptom.medicationHistory())) filled++;
        if (symptom.temperatureC() != null) filled++;
        return new SymptomView(symptom.chiefComplaint(), symptom.durationText(), symptom.severity(),
                symptom.temperatureC(), symptom.accompanyingSymptoms(), symptom.pastHistory(),
                symptom.allergyHistory(), symptom.medicationHistory(), symptom.symptomCategory(),
                Math.min(100, filled * 100 / 7));
    }

    private SymptomRow mergeSymptom(SymptomRow current, String text) {
        String duration = extractDuration(text);
        String severity = extractSeverity(text);
        BigDecimal temperature = extractTemperature(text);
        String accompanying = extractAccompanying(text);
        String past = containsAny(text, "既往", "以前", "之前", "高血压", "糖尿病", "哮喘", "手术", "病史")
                ? truncate(text, 500) : null;
        String allergy = containsAny(text, "过敏") ? truncate(text, 500) : null;
        String medication = containsAny(text, "服用", "吃了", "用药", "药物", "药") ? truncate(text, 500) : null;
        String category = current.symptomCategory() == null ? inferCategory(text) : current.symptomCategory();
        return new SymptomRow(
                current.consultationId(), current.chiefComplaint(),
                duration != null ? duration : current.durationText(),
                severity != null ? severity : current.severity(),
                temperature != null ? temperature : current.temperatureC(),
                accompanying != null ? accompanying : current.accompanyingSymptoms(),
                past != null ? past : current.pastHistory(),
                allergy != null ? allergy : current.allergyHistory(),
                medication != null ? medication : current.medicationHistory(),
                category,
                duration != null || current.durationFilled(),
                accompanying != null || current.accompanyingFilled(),
                past != null || current.pastHistoryFilled()
        );
    }

    private Map<String, Object> contextFor(ConsultationRow row, SymptomRow symptom, int round, boolean redFlag) {        Map<String, Object> context = new HashMap<>();
        context.put("chiefComplaint", row.chiefComplaint());
        context.put("round", round);
        context.put("redFlag", redFlag);
        if (symptom != null) {
            context.put("duration", symptom.durationText());
            context.put("severity", symptom.severity());
            context.put("temperatureC", symptom.temperatureC());
            context.put("accompanyingSymptoms", symptom.accompanyingSymptoms());
            context.put("pastHistory", symptom.pastHistory());
            context.put("allergyHistory", symptom.allergyHistory());
            context.put("medicationHistory", symptom.medicationHistory());
            context.put("symptomCategory", symptom.symptomCategory() == null ? "其他" : symptom.symptomCategory());
        }
        return context;
    }

    private String conversationHistory(long consultationId) {
        List<MessageRow> messages = repository.listMessages(consultationId);
        int from = Math.max(0, messages.size() - 20);
        StringBuilder text = new StringBuilder();
        for (int i = from; i < messages.size(); i++) {
            MessageRow message = messages.get(i);
            text.append("patient".equals(message.senderType()) ? "患者：" : "助手：")
                    .append(message.content()).append('\n');
        }
        return text.toString();
    }

    private List<String> missingForSubmit(SymptomRow symptom, int patientMessages, boolean redFlag) {
        List<String> missing = new ArrayList<>();
        if (redFlag) {
            return missing;
        }
        if (patientMessages < 3) {
            missing.add("至少完成 3 轮有效追问");
        }
        if (symptom == null) {
            missing.add("症状信息缺失");
            return missing;
        }
        int keySlots = 0;
        if (symptom.durationFilled()) keySlots++;
        if (symptom.accompanyingFilled()) keySlots++;
        if (symptom.pastHistoryFilled()) keySlots++;
        if (keySlots < 2) {
            List<String> names = new ArrayList<>();
            if (!symptom.durationFilled()) names.add("持续时间");
            if (!symptom.accompanyingFilled()) names.add("伴随症状");
            if (!symptom.pastHistoryFilled()) names.add("既往史");
            missing.add("还需补充" + String.join("、", names) + "中的至少 "
                    + (2 - keySlots) + " 项");
        }
        return missing;
    }

    private String symptomSummary(SymptomRow symptom) {
        if (symptom == null) {
            return "症状信息待补充";
        }
        return "主诉：" + defaultText(symptom.chiefComplaint(), "未填写")
                + "；持续时间：" + defaultText(symptom.durationText(), "未明确")
                + "；伴随症状：" + defaultText(symptom.accompanyingSymptoms(), "未明确")
                + "；既往史：" + defaultText(symptom.pastHistory(), "未提供")
                + "；过敏史：" + defaultText(symptom.allergyHistory(), "未提供") + "。";
    }

    private String fallbackAnalysis(SymptomRow symptom, boolean redFlag) {
        String summary = escape(symptomSummary(symptom));
        String risk = redFlag ? "high" : "low";
        String urgency = redFlag ? "立即就医" : "2-3 天内门诊";
        String analysis = redFlag
                ? "描述中出现急症警示信号，线上问诊不能替代急诊评估。"
                : "当前信息不足以给出确诊结论，建议结合线下检查进一步判断。";
        String advice = redFlag
                ? "请立即拨打 120 或前往最近医院急诊科。"
                : "注意休息，若症状加重请及时线下就医。";
        return "{\"summary\":\"" + summary + "\",\"analysis\":\"" + analysis + "\",\"advice\":\""
                + advice + "\",\"suggestedDepartmentCode\":\"general\",\"urgency\":\"" + urgency
                + "\",\"riskLevel\":\"" + risk + "\",\"symptomCategory\":\"其他\","
                + "\"careAdvice\":[\"保证休息\",\"监测症状变化\"],"
                + "\"visitSignals\":[\"呼吸困难\",\"持续高热\",\"意识改变\"]}";
    }

    private String slotJson(SymptomRow symptom) {
        Map<String, Object> slots = new LinkedHashMap<>();
        slots.put("duration", symptom.durationFilled());
        slots.put("accompanying", symptom.accompanyingFilled());
        slots.put("pastHistory", symptom.pastHistoryFilled());
        slots.put("allergy", notBlank(symptom.allergyHistory()));
        slots.put("medication", notBlank(symptom.medicationHistory()));
        slots.put("severity", notBlank(symptom.severity()));
        slots.put("temperature", symptom.temperatureC() != null);
        return JsonUtil.write(slots);
    }

    private String allPatientText(long consultationId) {
        StringBuilder text = new StringBuilder();
        for (MessageRow message : repository.listMessages(consultationId)) {
            if ("patient".equals(message.senderType())) {
                text.append(message.content()).append(' ');
            }
        }
        return text.toString();
    }

    private String extractDuration(String text) {
        Matcher matcher = DURATION_PATTERN.matcher(text);
        return matcher.find() ? matcher.group(1) + matcher.group(2) : null;
    }

    private String extractSeverity(String text) {
        if (containsAny(text, "轻微", "轻度", "一点点", "不严重")) {
            return "mild";
        }
        if (containsAny(text, "严重", "剧烈", "很难受", "受不了")) {
            return "severe";
        }
        if (containsAny(text, "一般", "中等", "还可以")) {
            return "moderate";
        }
        return null;
    }

    private BigDecimal extractTemperature(String text) {
        Matcher matcher = TEMPERATURE_PATTERN.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        try {
            return new BigDecimal(matcher.group(1));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String extractAccompanying(String text) {
        List<String> hits = new ArrayList<>();
        for (String symptom : ACCOMPANYING) {
            if (text.contains(symptom)) {
                hits.add(symptom);
            }
        }
        return hits.isEmpty() ? null : String.join("、", hits);
    }

    private String inferCategory(String text) {
        if (containsAny(text, "咳", "呼吸", "发热", "咽", "鼻", "痰")) {
            return "呼吸系统";
        }
        if (containsAny(text, "胸", "心", "血压", "心悸")) {
            return "循环系统";
        }
        if (containsAny(text, "皮肤", "皮疹", "瘙痒", "红疹")) {
            return "皮肤";
        }
        if (containsAny(text, "腹", "胃", "恶心", "呕吐", "腹泻", "便秘")) {
            return "消化系统";
        }
        if (containsAny(text, "头痛", "头晕", "失眠", "麻木")) {
            return "神经系统";
        }
        return "其他";
    }

    private CurrentUser requirePatient() {
        CurrentUser user = UserContext.require();
        if (!user.isPatient()) {
            throw AppException.forbidden("仅患者可使用问诊功能");
        }
        return user;
    }

    private ConsultationRow requireOwned(long id, CurrentUser user) {
        ConsultationRow row = repository.find(id);
        if (row == null || row.patientId() != user.id()) {
            throw AppException.notFound("问诊单不存在");
        }
        return row;
    }

    private int maxRounds() {
        return configService.getInt("consultation.max_rounds", 10);
    }

    private String generateNo() {
        String date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String random = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        return "C-" + date + "-" + random;
    }

    private boolean containsAny(String text, String... keywords) {
        if (text == null) {
            return false;
        }
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private String defaultText(String value, String defaultValue) {
        return notBlank(value) ? value : defaultValue;
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
    }
}
