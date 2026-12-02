package com.davemuirhead.metered_llm_gateway.completion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.davemuirhead.metered_llm_gateway.TestcontainersConfiguration;

@SpringBootTest(properties = {
        "stripe.api-key=sk_test_dummy",
        "mock-llm.latency=0ms"
})
@Import(TestcontainersConfiguration.class)
public class CompletionServiceTests {

    @Autowired
    CompletionService service;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    UsageLedger ledger;

    long tenantId;

    @BeforeEach
    void setUp() {
        // Delete child rows first because of the foreign keys
        jdbc.sql("DELETE FROM usage_events").update();
        jdbc.sql("DELETE FROM requests").update();
        jdbc.sql("DELETE FROM tenants").update();

        tenantId = jdbc.sql("""
                INSERT INTO tenants (name, api_key_hash, stripe_customer_id)
                VALUES ('Test Tenant', 'test-hash', 'cus_test')
                RETURNING id
                """)
                .query(Long.class)
                .single();
    }

    @Test
    void successfulRequestWritesExactlyTwoUsageEvents() {
        CompletionResponse response = service.complete(
                tenantId, new CompletionRequest("mock-1", "Hello world"));

        assertThat(requestStatus()).isEqualTo("COMPLETED");
        assertThat(usageEvents()).containsExactly(
                new EventRow("INPUT", 2, response.id() + ":input", "PENDING"),
                new EventRow("OUTPUT", 5, response.id() + ":output", "PENDING"));
    }

    @Test
    void failedLlmCallWritesNoUsageEvents() {
        assertThatThrownBy(() -> service.complete(
                tenantId, new CompletionRequest("mock-1", "[fail]")))
                .isInstanceOf(LlmException.class);

        assertThat(requestStatus()).isEqualTo("FAILED");
        assertThat(usageEvents()).isEmpty();
    }

    private String requestStatus() {
        return jdbc.sql("SELECT status FROM requests WHERE tenant_id = :tenantId")
                .param("tenantId", tenantId)
                .query(String.class)
                .single();
    }

    private List<EventRow> usageEvents() {
        return jdbc.sql("""
                SELECT meter, quantity, identifier, state
                FROM usage_events
                WHERE tenant_id = :tenantId
                ORDER BY meter
                """)
                .param("tenantId", tenantId)
                .query(EventRow.class)
                .list();
    }

    record EventRow(String meter, long quantity, String identifier, String state) {
    }

    @Test
    void crashLeavesStartedRequestThatCleanupMarksUnknown() {
        LlmClient crashingClient = (model, prompt) -> {
            throw new Error("Simulated crash");
        };
        CompletionService crashingService = new CompletionService(crashingClient, ledger);

        assertThatThrownBy(() -> crashingService.complete(
                tenantId, new CompletionRequest("mock-1", "Hello world")))
                .isInstanceOf(Error.class)
                .hasMessage("Simulated crash");

        assertThat(requestStatus()).isEqualTo("STARTED");
        assertThat(usageEvents()).isEmpty();

        assertThat(ledger.markStaleAsUnknown(Duration.ZERO)).isEqualTo(1);

        assertThat(requestStatus()).isEqualTo("UNKNOWN");
        assertThat(usageEvents()).isEmpty();
    }
}
