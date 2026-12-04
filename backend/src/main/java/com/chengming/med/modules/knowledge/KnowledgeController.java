package com.chengming.med.modules.knowledge;

import com.chengming.med.common.api.ApiResponse;
import com.chengming.med.common.auth.RequirePermission;
import com.chengming.med.modules.knowledge.dto.CategoryView;
import com.chengming.med.modules.knowledge.dto.KnowledgeDetail;
import com.chengming.med.modules.knowledge.dto.KnowledgeSummary;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 患者端与医生端共用的知识检索入口，只返回已发布内容。
 */
@RestController
@RequestMapping("/api/knowledge")
@RequirePermission("knowledge.read_published")
public class KnowledgeController {

    private final KnowledgeService service;

    public KnowledgeController(KnowledgeService service) {
        this.service = service;
    }

    @GetMapping("/search")
    public ApiResponse<List<KnowledgeSummary>> search(@RequestParam(required = false) String keyword,
                                                      @RequestParam(required = false) Long categoryId,
                                                      @RequestParam(required = false) Integer limit) {
        return ApiResponse.ok(service.search(keyword, categoryId, limit));
    }

    @GetMapping("/categories")
    public ApiResponse<List<CategoryView>> categories() {
        return ApiResponse.ok(service.categories(true));
    }

    @GetMapping("/{id}")
    public ApiResponse<KnowledgeDetail> detail(@PathVariable long id) {
        return ApiResponse.ok(service.getPublished(id));
    }
}
