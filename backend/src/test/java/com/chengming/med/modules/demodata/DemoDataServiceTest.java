package com.chengming.med.modules.demodata;

import com.chengming.med.common.config.SystemConfigService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DemoDataServiceTest {

    @Mock
    private DemoDataRepository repository;
    @Mock
    private SystemConfigService configService;

    @Test
    void missingSeedStateIsReportedExplicitly() {
        when(repository.state()).thenReturn(null);
        when(repository.counts()).thenReturn(Map.of("users", 0L));
        when(configService.getBoolean("demo.mode", false)).thenReturn(false);
        DemoDataService service = new DemoDataService(repository, configService);

        var status = service.status();

        assertThat(status.status()).isEqualTo("missing");
        assertThat(status.seedVersion()).isZero();
    }

    @Test
    void existingSeedStateIsReturnedWithCounts() {
        when(repository.state()).thenReturn(new DemoDataRepository.SeedState(
                "standard_demo_v1", 1, "completed", LocalDateTime.now(), "{\"users\":13}"));
        when(repository.counts()).thenReturn(Map.of("users", 13L, "consultations", 20L));
        when(configService.getBoolean("demo.mode", false)).thenReturn(true);
        DemoDataService service = new DemoDataService(repository, configService);

        var status = service.status();

        assertThat(status.seedKey()).isEqualTo("standard_demo_v1");
        assertThat(status.demoMode()).isTrue();
        assertThat(status.counts()).containsEntry("consultations", 20L);
    }
}
