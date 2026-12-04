package com.chengming.med.modules.knowledge;

import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.knowledge.dto.KnowledgeDetail;
import com.chengming.med.modules.knowledge.dto.KnowledgeRequest;
import com.chengming.med.modules.knowledge.dto.KnowledgeSummary;
import com.chengming.med.support.TestFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KnowledgeServiceTest {

    @Mock
    private KnowledgeRepository repository;
    @Mock
    private AuditService auditService;

    private KnowledgeService service;

    @BeforeEach
    void setUp() {
        TestFixtures.loginAs(TestFixtures.admin());
        service = new KnowledgeService(repository, auditService);
    }

    @AfterEach
    void tearDown() {
        TestFixtures.logout();
    }

    private KnowledgeDetail detail(long id, String status) {
        return new KnowledgeDetail(id, "上呼吸道感染护理", 1, "呼吸系统", "摘要", "正文内容足够长",
                List.of("咳嗽"), "来源", status, null, 6L, "苏蔓", null, null,
                LocalDateTime.now(), LocalDateTime.now(), LocalDateTime.now());
    }

    @Test
    void approvePendingKnowledgePublishesIt() {
        when(repository.findAny(4)).thenReturn(detail(4, "pending"));

        service.review(4, "approve", null);

        verify(repository).updateStatus(eq(4L), eq("published"), eq(1L), eq(null), any());
        verify(auditService).record(eq("knowledge.approve"), eq("knowledge_item"), eq(4L), any(), any());
    }

    @Test
    void rejectRequiresReasonAndOnlyFromPending() {
        when(repository.findAny(4)).thenReturn(detail(4, "pending"));
        assertThatThrownBy(() -> service.review(4, "reject", "  "))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("驳回必须填写原因");

        when(repository.findAny(5)).thenReturn(detail(5, "published"));
        assertThatThrownBy(() -> service.review(5, "reject", "内容不准确"))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("待审核");
        verify(repository, never()).updateStatus(eq(4L), any(), any(), any(), any());
    }

    @Test
    void offlineOnlyAllowedForPublishedContent() {
        when(repository.findAny(7)).thenReturn(detail(7, "published"));

        service.review(7, "offline", "指南更新");

        verify(repository).updateStatus(7, "offline", 1L, "指南更新", null);
    }

    @Test
    void searchUsesRecentWhenKeywordBlankAndFulltextOtherwise() {
        when(repository.recentPublished(null, 5)).thenReturn(List.of());
        when(repository.searchPublished("咳嗽", null, 3)).thenReturn(List.of(
                new KnowledgeSummary(1, "咳嗽护理", 1, "呼吸系统", "摘要", "published",
                        "来源", LocalDateTime.now(), LocalDateTime.now(), 3.2)));

        service.search("  ", null, 5);
        verify(repository).recentPublished(null, 5);

        List<KnowledgeSummary> results = service.search(" 咳嗽 ", null, 3);
        assertThat(results).hasSize(1);
        verify(repository).searchPublished("咳嗽", null, 3);
    }

    @Test
    void createRejectsInvalidCategoryAndShortContent() {
        assertThatThrownBy(() -> service.create(new KnowledgeRequest(
                "标题不够长", 99L, null, "短内容", List.of(), null)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("分类");

        when(repository.activeCategoryExists(1L)).thenReturn(true);
        assertThatThrownBy(() -> service.create(new KnowledgeRequest(
                "正常标题", 1L, null, "太短", List.of(), null)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("正文");
        verify(repository, never()).insert(any(), anyLong(), any(), any(), any(), any(), any());
    }

    @Test
    void categoryWithItemsCannotBeDeleted() {
        when(repository.categoryItemCount(2)).thenReturn(3L);

        assertThatThrownBy(() -> service.deleteCategory(2))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("仍有知识内容");
        verify(repository, never()).deleteCategory(2);
    }

    @Test
    void unpublishedKnowledgeIsNotVisibleToPatients() {
        when(repository.findPublished(9)).thenReturn(null);

        assertThatThrownBy(() -> service.getPublished(9))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("不存在或已下架");
    }
}
