package com.chengming.med.service;

import com.chengming.med.domain.modelmonitor.MonitorThresholds;
import com.chengming.med.dto.modelmonitor.BadCaseRequest;
import com.chengming.med.dto.modelmonitor.QualityReviewRequest;
import com.chengming.med.exception.AppException;
import com.chengming.med.repository.ModelMonitorRepository;
import com.chengming.med.support.TestFixtures;
import java.sql.Timestamp;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;


@ExtendWith(MockitoExtension.class)
class ModelMonitorServiceTest {

    @Mock
    private SystemConfigService configService;
    @Mock
    private AuditService auditService;

    private ModelMonitorService service;

    @BeforeEach
    void setUp() {
        TestFixtures.loginAs(TestFixtures.admin());
    }

    @AfterEach
    void tearDown() {
        TestFixtures.logout();
    }

    @Test
    void successRateExcludesDegradedCalls() {
        ModelMonitorRepository repository = new ModelMonitorRepository(null) {
            @Override
            public long count(String sql, Object... args) {
                if (sql.contains("status = 'success'")) return 91;
                if (sql.contains("status = 'failed'")) return 4;
                if (sql.contains("status = 'degraded'")) return 5;
                return 100;
            }

            @Override
            public double averageLatency(Timestamp from) {
                return 800;
            }

            @Override
            public MonitorThresholds thresholds() {
                return new MonitorThresholds(3.0, 5000);
            }
        };
        service = new ModelMonitorService(repository, configService, auditService);

        var metrics = service.overview(7);

        assertThat(metrics.totalCalls()).isEqualTo(100);
        assertThat(metrics.successRate()).isEqualTo(95.8);
        assertThat(metrics.failureRate()).isEqualTo(4.2);
        assertThat(metrics.degradedRate()).isEqualTo(5.0);
        assertThat(metrics.alertMessage()).contains("失败率");
    }

    @Test
    void reviewRejectsOutOfRangeScore() {
        service = new ModelMonitorService(org.mockito.Mockito.mock(ModelMonitorRepository.class),
                configService, auditService);

        assertThatThrownBy(() -> service.review(1, new QualityReviewRequest(6, "差")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("1-5");
    }

    @Test
    void resolvingAlreadyResolvedBadCaseReturnsConflict() {
        ModelMonitorRepository repository = org.mockito.Mockito.mock(ModelMonitorRepository.class);
        when(repository.resolveBadCase(3, 1)).thenReturn(0);
        service = new ModelMonitorService(repository, configService, auditService);

        assertThatThrownBy(() -> service.resolveBadCase(3))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("已处理");
    }

    @Test
    void badCaseIssueMustBeDescriptive() {
        ModelMonitorRepository repository = org.mockito.Mockito.mock(ModelMonitorRepository.class);
        service = new ModelMonitorService(repository, configService, auditService);

        assertThatThrownBy(() -> service.markBadCase(
                new com.chengming.med.dto.modelmonitor.BadCaseRequest(1L, "差")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("5-512");
    }
}
