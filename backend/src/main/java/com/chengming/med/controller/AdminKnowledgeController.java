package com.chengming.med.controller;

import com.chengming.med.common.response.ApiResponse;
import com.chengming.med.common.response.PageResult;
import com.chengming.med.dto.knowledge.CategoryRequest;
import com.chengming.med.dto.knowledge.CategoryView;
import com.chengming.med.dto.knowledge.KnowledgeDetail;
import com.chengming.med.dto.knowledge.KnowledgeRequest;
import com.chengming.med.dto.knowledge.KnowledgeReviewRequest;
import com.chengming.med.dto.knowledge.KnowledgeSummary;
import com.chengming.med.security.RequirePermission;
import com.chengming.med.service.KnowledgeService;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/admin/knowledge")
@RequirePermission("admin.knowledge.manage")
public class AdminKnowledgeController {

    private final KnowledgeService service;

    public AdminKnowledgeController(KnowledgeService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<PageResult<KnowledgeSummary>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.ok(service.adminPage(keyword, status, categoryId, page, pageSize));
    }

    @GetMapping("/categories")
    public ApiResponse<List<CategoryView>> categories() {
        return ApiResponse.ok(service.categories(false));
    }

    @PostMapping("/categories")
    public ApiResponse<CategoryView> createCategory(@RequestBody CategoryRequest request) {
        return ApiResponse.ok(service.createCategory(request));
    }

    @PutMapping("/categories/{id}")
    public ApiResponse<CategoryView> updateCategory(@PathVariable long id, @RequestBody CategoryRequest request) {
        return ApiResponse.ok(service.updateCategory(id, request));
    }

    @DeleteMapping("/categories/{id}")
    public ApiResponse<Void> deleteCategory(@PathVariable long id) {
        service.deleteCategory(id);
        return ApiResponse.ok();
    }

    @GetMapping("/{id}")
    public ApiResponse<KnowledgeDetail> detail(@PathVariable long id) {
        return ApiResponse.ok(service.adminDetail(id));
    }

    @PostMapping
    public ApiResponse<KnowledgeDetail> create(@RequestBody KnowledgeRequest request) {
        return ApiResponse.ok(service.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<KnowledgeDetail> update(@PathVariable long id, @RequestBody KnowledgeRequest request) {
        return ApiResponse.ok(service.update(id, request));
    }

    @PostMapping("/{id}/review")
    public ApiResponse<KnowledgeDetail> review(@PathVariable long id, @RequestBody KnowledgeReviewRequest request) {
        return ApiResponse.ok(service.review(id, request.action(), request.reason()));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable long id) {
        service.delete(id);
        return ApiResponse.ok();
    }
}
