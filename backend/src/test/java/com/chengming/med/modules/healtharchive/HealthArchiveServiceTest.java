package com.chengming.med.modules.healtharchive;

import com.chengming.med.common.audit.AuditService;
import com.chengming.med.common.error.AppException;
import com.chengming.med.modules.healtharchive.dto.CreateHealthRecordRequest;
import com.chengming.med.support.TestFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HealthArchiveServiceTest {

    @Mock
    private HealthArchiveRepository repository;
    @Mock
    private AuditService auditService;

    private HealthArchiveService service;

    @BeforeEach
    void setUp() {
        TestFixtures.loginAs(TestFixtures.patient());
        service = new HealthArchiveService(repository, auditService);
    }

    @AfterEach
    void tearDown() {
        TestFixtures.logout();
    }

    @Test
    void bloodPressureRequiresBothValues() {
        assertThatThrownBy(() -> service.addRecord(new CreateHealthRecordRequest(
                "blood_pressure", new BigDecimal("128"), null, "mmHg", LocalDateTime.now(), null)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("舒张压");
    }

    @Test
    void highTemperatureIsMarkedAbnormal() {
        when(repository.insertRecord(eq(10L), eq("temperature"), eq(new BigDecimal("38.5")), eq(null),
                eq("℃"), any(), eq(true), eq(null))).thenReturn(21L);

        var view = service.addRecord(new CreateHealthRecordRequest(
                "temperature", new BigDecimal("38.5"), null, null, LocalDateTime.now(), null));

        assertThat(view.abnormal()).isTrue();
        verify(repository).insertRecord(eq(10L), eq("temperature"), eq(new BigDecimal("38.5")),
                eq(null), eq("℃"), any(), eq(true), eq(null));
    }

    @Test
    void invalidMetricTypeIsRejectedForTrends() {
        assertThatThrownBy(() -> service.trends("unknown", 30))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("类型");
        verify(repository, org.mockito.Mockito.never()).trends(anyLong(), anyString(), any(Integer.class));
    }

    @Test
    void doctorCannotAccessPatientArchive() {
        TestFixtures.loginAs(TestFixtures.doctor());

        assertThatThrownBy(() -> service.reports())
                .isInstanceOf(AppException.class)
                .hasMessageContaining("仅患者");
        verify(repository, org.mockito.Mockito.never()).listReports(anyLong());
    }
}
