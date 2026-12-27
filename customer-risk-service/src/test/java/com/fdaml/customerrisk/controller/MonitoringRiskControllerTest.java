package com.fdaml.customerrisk.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.customerrisk.service.CustomerRiskQueryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "fdaml.monitoring-risk.key=0123456789abcdef0123456789abcdef")
@ActiveProfiles("test")
@AutoConfigureMockMvc
class MonitoringRiskControllerTest {
    private static final String PATH = "/api/v1/internal/monitoring/customer-risk/";
    private static final String KEY = "0123456789abcdef0123456789abcdef";
    @Autowired MockMvc mvc;

    @Test
    void requiresDedicatedKeyAndReturnsOnlyTheRiskSnapshot() throws Exception {
        mvc.perform(get(PATH + "CUS-10025")).andExpect(status().isForbidden());
        mvc.perform(get(PATH + "CUS-10025").header("X-Monitoring-Risk-Key", "wrong"))
                .andExpect(status().isForbidden());
        mvc.perform(get(PATH + "CUS-404").header("X-Monitoring-Risk-Key", KEY))
                .andExpect(status().isNotFound());
        mvc.perform(get(PATH + "CUS-10025").header("X-Monitoring-Risk-Key", KEY))
                .andExpect(status().isOk()).andExpect(jsonPath("$.customerId").value("CUS-10025"))
                .andExpect(jsonPath("$.riskScore").value(68)).andExpect(jsonPath("$.riskBand").value("HIGH"))
                .andExpect(jsonPath("$.factors").doesNotExist());
    }

    @Test
    void unconfiguredCredentialFailsClosed() {
        CustomerRiskQueryService query = mock(CustomerRiskQueryService.class);
        MonitoringRiskController controller = new MonitoringRiskController(query, "short");
        assertThatThrownBy(() -> controller.snapshot("CUS-1", "short"))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.errorCode())
                        .isEqualTo(ErrorCode.DEPENDENCY_UNAVAILABLE));
        verifyNoInteractions(query);
    }
}
