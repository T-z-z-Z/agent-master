package com.chengming.med.modules.knowledge;

import com.chengming.med.common.api.PageResult;
import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.auth.CurrentUser;
import com.chengming.med.common.auth.UserContext;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.knowledge.dto.CategoryRequest;
import com.chengming.med.modules.knowledge.dto.CategoryView;
import com.chengming.med.modules.knowledge.dto.KnowledgeDetail;
import com.chengming.med.modules.knowledge.dto.KnowledgeRequest;
import com.chengming.med.modules.knowledge.dto.KnowledgeSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 知识内容生命周期与检索。只有 published 状态参与患者端与医生端检索。
 */
@Service
public class KnowledgeService {

    private static final Set<String> REVIEW_ACTIONS = Set.of("approve", "reject", "offline", "resubmit");

    private final KnowledgeRepository repository;
    private final AuditService auditService;

    public KnowledgeService(KnowledgeRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    public List<KnowledgeSummary> search(String keyword, Long categoryId, Integer limit) {
        String trimmed = keyword == null ? "" : keyword.trim();
        int size = limit == null ? 5 : Math.max(1, Math.min(limit, 20));
        if (trimmed.isEmpty()) {
            return repository.recentPublished(categoryId, size);
        }
        return repository.searchPublished(trimmed, categoryId, size);
    }

    public KnowledgeDetail getPublished(long id) {
        KnowledgeDetail detail = repository.findPublished(id);
        if (detail == null) {
            throw AppException.notFound("知识内容不存在或已下架");
        }
        return detail;
    }

    public List<CategoryView> categories(boolean activeOnly) {
        return repository.categories(activeOnly);
    }

    public PageResult<KnowledgeSummary> adminPage(String keyword, String status, Long categoryId,
                                                  int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(pageSize, 100));
        List<KnowledgeSummary> items = repository.adminPage(keyword, status, categoryId, safePage, safeSize);
        long total = repository.adminCount(keyword, status, categoryId);
        return PageResult.of(items, total, safePage, safeSize);
    }

    public KnowledgeDetail adminDetail(long id) {
        KnowledgeDetail detail = repository.findAny(id);
        if (detail == null) {
            throw AppException.notFound("知识内容不存在");
        }
        return detail;
    }

    @Transactional
    public KnowledgeDetail create(KnowledgeRequest request) {
        CurrentUser user = UserContext.require();
        validateRequest(request);
        long id = repository.insert(request.title().trim(), request.categoryId(),
                summaryOf(request), request.content().trim(), request.keywords(), request.source(),
                user.id());
        auditService.record("knowledge.create", "knowledge_item", id, null,
                "{\"status\":\"pending\"}");
        return repository.findAny(id);
    }

    @Transactional
    public KnowledgeDetail update(long id, KnowledgeRequest request) {
        KnowledgeDetail existing = repository.findAny(id);
        if (existing == null || "deleted".equals(existing.status())) {
            throw AppException.notFound("知识内容不存在");
        }
        validateRequest(request);
        repository.updateContent(id, request.title().trim(), request.categoryId(),
                summaryOf(request), request.content().trim(), request.keywords(), request.source());
        auditService.record("knowledge.update", "knowledge_item", id,
                "{\"status\":\"" + existing.status() + "\"}", "{\"status\":\"pending\"}");
        return repository.findAny(id);
    }

    @Transactional
    public KnowledgeDetail review(long id, String action, String reason) {
        CurrentUser user = UserContext.require();
        if (action == null || !REVIEW_ACTIONS.contains(action)) {
            throw AppException.badRequest("审核动作不合法");
        }
        KnowledgeDetail existing = repository.findAny(id);
        if (existing == null || "deleted".equals(existing.status())) {
            throw AppException.notFound("知识内容不存在");
        }
        String status = existing.status();
        switch (action) {
            case "approve" -> {
                requireStatus(status, "pending", "只有待审核内容可以通过");
                repository.updateStatus(id, "published", user.id(), null, LocalDateTime.now());
            }
            case "reject" -> {
                requireStatus(status, "pending", "只有待审核内容可以驳回");
                if (reason == null || reason.isBlank()) {
                    throw AppException.badRequest("驳回必须填写原因");
                }
                repository.updateStatus(id, "rejected", user.id(), reason.trim(), null);
            }
            case "offline" -> {
                requireStatus(status, "published", "只有已发布内容可以下架");
                repository.updateStatus(id, "offline", user.id(), reason, null);
            }
            case "resubmit" -> {
                if (!Set.of("rejected", "offline").contains(status)) {
                    throw AppException.badRequest("当前状态不能重新提交审核");
                }
                repository.updateStatus(id, "pending", null, null, null);
            }
            default -> throw AppException.badRequest("审核动作不合法");
        }
        auditService.record("knowledge." + action, "knowledge_item", id,
                "{\"status\":\"" + status + "\"}", "{\"status\":\"" + targetStatus(action) + "\"}");
        return repository.findAny(id);
    }

    @Transactional
    public void delete(long id) {
        KnowledgeDetail existing = repository.findAny(id);
        if (existing == null || "deleted".equals(existing.status())) {
            throw AppException.notFound("知识内容不存在");
        }
        repository.softDelete(id);
        auditService.record("knowledge.delete", "knowledge_item", id,
                "{\"status\":\"" + existing.status() + "\"}", "{\"status\":\"deleted\"}");
    }

    @Transactional
    public CategoryView createCategory(CategoryRequest request) {
        String name = validateCategory(request);
        if (repository.categoryNameExists(name, null)) {
            throw AppException.conflict("分类名称已存在");
        }
        long id = repository.insertCategory(name, request.sortOrder() == null ? 0 : request.sortOrder());
        auditService.record("knowledge.category.create", "knowledge_category", id, null, null);
        return repository.categories(false).stream().filter(c -> c.id() == id).findFirst()
                .orElseThrow(() -> AppException.notFound("分类创建失败"));
    }

    @Transactional
    public CategoryView updateCategory(long id, CategoryRequest request) {
        String name = validateCategory(request);
        if (repository.categoryNameExists(name, id)) {
            throw AppException.conflict("分类名称已存在");
        }
        repository.updateCategory(id, name, request.sortOrder() == null ? 0 : request.sortOrder(), "active");
        auditService.record("knowledge.category.update", "knowledge_category", id, null, null);
        return repository.categories(false).stream().filter(c -> c.id() == id).findFirst()
                .orElseThrow(() -> AppException.notFound("分类不存在"));
    }

    @Transactional
    public void deleteCategory(long id) {
        if (repository.categoryItemCount(id) > 0) {
            throw AppException.conflict("该分类下仍有知识内容，请先迁移或删除关联内容");
        }
        repository.deleteCategory(id);
        auditService.record("knowledge.category.delete", "knowledge_category", id, null, null);
    }

    private void validateRequest(KnowledgeRequest request) {
        if (request == null) {
            throw AppException.badRequest("知识内容不能为空");
        }
        if (request.title() == null || request.title().trim().length() < 4 || request.title().trim().length() > 255) {
            throw AppException.badRequest("标题长度需在 4-255 个字符之间");
        }
        if (request.categoryId() == null || !repository.activeCategoryExists(request.categoryId())) {
            throw AppException.badRequest("请选择有效的知识分类");
        }
        if (request.content() == null || request.content().trim().length() < 20) {
            throw AppException.badRequest("正文内容过短，至少 20 个字符");
        }
        if (request.keywords() != null && request.keywords().size() > 10) {
            throw AppException.badRequest("关键词最多 10 个");
        }
    }

    private String summaryOf(KnowledgeRequest request) {
        if (request.summary() != null && !request.summary().isBlank()) {
            return request.summary().trim();
        }
        String content = request.content().trim();
        return content.length() <= 120 ? content : content.substring(0, 120) + "…";
    }

    private String validateCategory(CategoryRequest request) {
        if (request == null || request.name() == null || request.name().trim().length() < 2
                || request.name().trim().length() > 64) {
            throw AppException.badRequest("分类名称长度需在 2-64 个字符之间");
        }
        return request.name().trim();
    }

    private void requireStatus(String current, String expected, String message) {
        if (!expected.equals(current)) {
            throw AppException.conflict(message);
        }
    }

    private String targetStatus(String action) {
        return switch (action) {
            case "approve" -> "published";
            case "reject" -> "rejected";
            case "offline" -> "offline";
            default -> "pending";
        };
    }
}
