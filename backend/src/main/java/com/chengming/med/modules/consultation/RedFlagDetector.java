package com.chengming.med.modules.consultation;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 红旗症状识别。规则独立于模型，模型不可用时仍能拦截急症。
 */
@Component
public class RedFlagDetector {

    private static final List<String> KEYWORDS = List.of(
            "呼吸困难", "喘不上气", "窒息", "胸痛", "胸口压榨", "意识不清", "昏迷", "抽搐",
            "大出血", "吐血", "呕血", "便血", "血便", "言语不清", "口角歪斜", "偏瘫",
            "肢体无力", "剧烈头痛", "过敏性休克", "服药过量", "自杀", "高热惊厥"
    );

    public boolean containsRedFlag(String text) {
        return !matches(text).isEmpty();
    }

    public List<String> matches(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String normalized = text.replace(" ", "");
        List<String> hits = new ArrayList<>();
        for (String keyword : KEYWORDS) {
            if (normalized.contains(keyword)) {
                hits.add(keyword);
            }
        }
        if (normalized.matches(".*(体温|发烧|发热)\\D{0,4}(4[0-9]|3[9]\\.[5-9])(\\.\\d)?\\s*(度|℃).*")) {
            hits.add("超高热");
        }
        return hits;
    }
}
