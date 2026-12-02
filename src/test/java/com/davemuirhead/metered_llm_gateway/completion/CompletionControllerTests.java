package com.davemuirhead.metered_llm_gateway.completion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

import com.davemuirhead.metered_llm_gateway.TestcontainersConfiguration;
import com.davemuirhead.metered_llm_gateway.tenant.ApiKeyAuthenticator;

/**
 * Test that:
 * <ul>
 * <li>A valid key returns 200 and saves usage for that key's tenant.</li>
 * <li>A missing header, a Basic ... header and an unknown key each
 * return 401.</li>
 * <li>A suspended tenant returns 403.</li>
 * <li>An invalid body returns 400.</li>
 * <li>A prompt containing [fail] returns 502.</li>
 * <li>ApiKeyAuthenticator.hash("abc") returns
 * ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad.</li>
 * </ul>
 */
@SpringBootTest(properties = {
        "stripe.api-key=sk_test_dummy",
        "mock-llm.latency=0ms"
})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public class CompletionControllerTests {

    private static final String API_KEY = "test-key-active";
    private static final String SUSPENDED_API_KEY = "test-key-suspended";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    long tenantId;

    @BeforeEach
    void setUp() {
        // Delete child rows first because of the foreign keys
        jdbc.sql("DELETE FROM usage_events").update();
        jdbc.sql("DELETE FROM requests").update();
        jdbc.sql("DELETE FROM tenants").update();

        tenantId = insertTenant("Active Tenant", API_KEY, "cus_active", "ACTIVE");
        insertTenant("Suspended Tenant", SUSPENDED_API_KEY, "cus_suspended", "SUSPENDED");
    }

    private long insertTenant(String name, String apiKey, String customerId, String status) {
        return jdbc.sql("""
                INSERT INTO tenants (name, api_key_hash, stripe_customer_id, access_status)
                VALUES (:name, :hash, :customerId, :status)
                RETURNING id
                """)
                .param("name", name)
                .param("hash", ApiKeyAuthenticator.hash(apiKey))
                .param("customerId", customerId)
                .param("status", status)
                .query(Long.class)
                .single();
    }

    @Test
    void validKeyReturns200AndSavesUsageForThatTenants() throws Exception {
        mvc.perform(post("/v1/completions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + API_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"model": "mock-1", "prompt": "Hello world"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inputTokens").value(2))
                .andExpect(jsonPath("$.outputTokens").value(5));

        long events = jdbc.sql("SELECT count(*) FROM usage_events WHERE tenant_id = :tenantId")
                .param("tenantId", tenantId)
                .query(Long.class)
                .single();
        assertThat(events).isEqualTo(2);

    }

    @Test
    void missingHeaderReturns401() throws Exception {
        mvc.perform(post("/v1/completions")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"model": "mock-1", "prompt": "Hello"}
                        """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void basicAuthHeaderReturns401() throws Exception {
        String credentials = HttpHeaders.encodeBasicAuth("user", API_KEY, StandardCharsets.UTF_8);
        mvc.perform(post("/v1/completions")
                .header(HttpHeaders.AUTHORIZATION, "Basic " + credentials)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"model": "mock-1", "prompt": "Hello"}
                        """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unknownKeyReturns401() throws Exception {
        mvc.perform(post("/v1/completions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer unknown-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"model": "mock-1", "prompt": "Hello"}
                        """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void suspendedTenantReturns403() throws Exception {
        mvc.perform(post("/v1/completions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + SUSPENDED_API_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"model": "mock-1", "prompt": "Hello"}
                        """))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidBodyReturns400() throws Exception {
        mvc.perform(post("/v1/completions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + API_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        not a valid JSON body
                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void promptContainingFailReturns502() throws Exception {
        mvc.perform(post("/v1/completions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + API_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"model": "mock-1", "prompt": "[fail]"}
                        """))
                .andExpect(status().isBadGateway());
    }

    @Test
    void apiKeyAuthenticatorHashReturnsExpectedValue() {
        String hash = ApiKeyAuthenticator.hash("abc");
        assertThat(hash).isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }
}
