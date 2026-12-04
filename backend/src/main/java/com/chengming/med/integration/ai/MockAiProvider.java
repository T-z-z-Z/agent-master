package com.chengming.med.integration.ai;

import com.chengming.med.dto.ai.AiCallRequest;
import java.util.Locale;
import org.springframework.stereotype.Component;


/**
 * 演示模式模型实现：不访问外部网络，输出稳定、可复现，便于课程演示与答辩。
 * 当上下文包含 simulateFailure=true 时主动抛错，用于验证降级链路。
 */
@Component
public class MockAiProvider implements AiProvider {

    @Override
    public String generate(AiCallRequest request) {
        if (request.contextBoolean("simulateFailure")) {
            throw new IllegalStateException("演示模式模拟模型不可用");
        }
        String taskType = request.taskType() == null ? "" : request.taskType();
        return switch (taskType) {
            case "consultation_chat" -> consultationChat(request);
            case "consultation_analysis" -> consultationAnalysis(request);
            case "health_disease", "health_medication", "health_report" -> healthAnswer(request);
            case "diagnosis_support" -> diagnosisSupport(request);
            case "medical_record_draft" -> medicalRecordDraft(request);
            case "knowledge_classify" -> knowledgeClassify(request);
            default -> "演示模式已收到请求，当前任务类型为 " + taskType + "。";
        };
    }

    private String consultationChat(AiCallRequest request) {
        if (request.contextBoolean("redFlag")) {
            return "您描述的情况包含需要警惕的急症信号。请立即拨打 120 或前往最近医院急诊科，不要等待线上回复。";
        }
        int round = parseRound(request.contextValue("round"));
        if (round <= 1) {
            return "我已了解您的主诉。请问症状持续多久了？期间有没有加重或缓解？";
        }
        if (round == 2) {
            return "这段时间症状属于轻微、一般还是较重？是否伴随发热、咳嗽、咽痛、胸闷等情况？";
        }
        if (round == 3) {
            return "过去是否有类似症状或慢性病史？目前是否在服用药物，是否有药物过敏？";
        }
        return "您提供的信息已比较完整。可以继续补充细节，或点击“生成分析”查看本次问诊建议。";
    }

    private String consultationAnalysis(AiCallRequest request) {
        String chief = escape(request.contextString("chiefComplaint", "身体不适"));
        String duration = escape(request.contextString("duration", "未明确"));
        String accompanying = escape(request.contextString("accompanyingSymptoms", "无明显伴随症状"));
        String past = escape(request.contextString("pastHistory", "无特殊"));
        String allergy = escape(request.contextString("allergyHistory", "未提供"));
        boolean redFlag = request.contextBoolean("redFlag");
        String severity = request.contextString("severity", "moderate");
        String category = request.contextString("symptomCategory", "其他");
        String department = suggestedDepartment(category, chief);
        String risk = redFlag ? "high" : ("severe".equals(severity) ? "medium" : "low");
        String urgency = redFlag ? "立即就医" : ("severe".equals(severity) ? "尽快门诊" : "2-3 天内门诊");
        String analysis = redFlag
                ? "描述中出现急症警示信号，线上问诊不能替代急诊评估。"
                : "症状以" + category + "表现为主，目前信息不足以给出确诊结论，建议结合线下检查进一步判断。";
        String advice = redFlag
                ? "请立即拨打 120 或前往最近医院急诊科，不要自行驾车或等待。"
                : "注意休息与补水，记录症状变化；若出现呼吸困难、持续高热或明显加重，请及时线下就医。";
        return "{"
                + "\"summary\":\"主诉：" + chief + "；持续时间：" + duration + "；伴随症状：" + accompanying
                + "；既往史：" + past + "；过敏史：" + allergy + "。\","
                + "\"analysis\":\"" + analysis + "\","
                + "\"advice\":\"" + advice + "\","
                + "\"suggestedDepartmentCode\":\"" + department + "\","
                + "\"urgency\":\"" + urgency + "\","
                + "\"riskLevel\":\"" + risk + "\","
                + "\"symptomCategory\":\"" + category + "\","
                + "\"careAdvice\":[\"保证休息与饮水\",\"监测体温和症状变化\",\"避免自行使用处方药\"],"
                + "\"visitSignals\":[\"呼吸困难或胸痛\",\"持续高热超过 3 天\",\"意识改变或无法进食\"]"
                + "}";
    }

    private String healthAnswer(AiCallRequest request) {
        String question = request.contextString("question", "");
        String type = request.taskType();
        String prefix = switch (type) {
            case "health_medication" -> "关于用药，我只能提供一般性安全原则，不给出个体化剂量。";
            case "health_report" -> "报告解读需要结合原始参考区间和医生面诊，以下仅为一般性说明。";
            default -> "以下为一般性健康科普，不能替代医生面诊。";
        };
        String body = question.contains("咳")
                ? "咳嗽常见于上呼吸道感染、过敏或环境刺激。建议补充水分、保持空气湿润，并观察是否出现发热、气促或咳血。"
                : question.contains("血压")
                ? "血压受情绪、测量姿势和作息影响。建议固定时间安静休息后测量并记录，若持续明显升高或伴随头痛、胸闷，请及时就医。"
                : "建议记录症状出现时间、诱因和变化过程，必要时携带既往资料线下就诊。";
        return prefix + body + "如症状持续或加重，请及时前往正规医疗机构。";
    }

    private String diagnosisSupport(AiCallRequest request) {
        String symptoms = request.contextString("symptoms", "当前症状");
        return "辅助诊断提示：结合" + symptoms + "，需重点排除常见急症与危险因素。"
                + "本建议仅用于医生参考，请结合查体、检验检查与既往史作出最终判断。";
    }

    private String medicalRecordDraft(AiCallRequest request) {
        String chief = escape(request.contextString("chiefComplaint", "身体不适"));
        String summary = escape(request.contextString("symptomSummary", "症状描述见问诊记录"));
        String advice = escape(request.contextString("aiAdvice", "建议必要时线下复诊"));
        return "{"
                + "\"chiefComplaint\":\"" + chief + "\","
                + "\"presentIllness\":\"" + summary + "。起病经过及伴随症状详见问诊记录。\","
                + "\"diagnosisOpinion\":\"结合现有资料考虑相关系统疾病可能，具体诊断需结合查体与辅助检查。\","
                + "\"medicalAdvice\":\"" + advice + "；如症状加重请及时复诊。\""
                + "}";
    }

    private String knowledgeClassify(AiCallRequest request) {
        String title = request.contextString("title", "");
        if (title.contains("发热") || title.contains("咳")) {
            return "呼吸系统";
        }
        if (title.contains("血压") || title.contains("心")) {
            return "心血管系统";
        }
        return "通用健康";
    }

    private int parseRound(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (Exception ex) {
            return 1;
        }
    }

    private String suggestedDepartment(String category, String chief) {
        String text = (category + chief).toLowerCase(Locale.ROOT);
        if (text.contains("胸") || text.contains("心")) {
            return "cardiology";
        }
        if (text.contains("皮肤") || text.contains("皮疹") || text.contains("瘙痒")) {
            return "dermatology";
        }
        if (text.contains("儿童") || text.contains("小儿")) {
            return "pediatrics";
        }
        if (text.contains("呼吸") || text.contains("咳") || text.contains("发热") || text.contains("痰")) {
            return "respiratory";
        }
        if (text.contains("咽") || text.contains("鼻") || text.contains("耳")) {
            return "ent";
        }
        return "general";
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
    }
}
