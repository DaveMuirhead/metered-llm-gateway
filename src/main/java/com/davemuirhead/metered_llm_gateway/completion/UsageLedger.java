package com.davemuirhead.metered_llm_gateway.completion;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class UsageLedger {

    private final JdbcClient jdbc;

    public UsageLedger(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void start(UUID requestId, long tenantId, String model) {
        jdbc.sql("""
                INSERT INTO requests (id, tenant_id, model, status)
                VALUES (:id, :tenantId, :model, 'STARTED')
                """)
                .param("id", requestId)
                .param("tenantId", tenantId)
                .param("model", model)
                .update();
    }

    @Transactional
    public void complete(UUID requestId, TokenUsage usage, Instant occurredAt) {
        OffsetDateTime timestamp = occurredAt.atOffset(ZoneOffset.UTC);

        long tenantId = jdbc.sql("""
                UPDATE requests
                SET status = 'COMPLETED',
                    input_tokens = :inputTokens,
                    output_tokens = :outputTokens,
                    completed_at = :completedAt
                WHERE id = :id AND status IN ('STARTED', 'UNKNOWN')
                RETURNING tenant_id
                """)
                .param("inputTokens", usage.inputTokens())
                .param("outputTokens", usage.outputTokens())
                .param("completedAt", timestamp)
                .param("id", requestId)
                .query(Long.class)
                .optional()
                .orElseThrow(() -> new IllegalStateException(
                        "Request cannot be completed: " + requestId));

        insertEvent(requestId, tenantId, "INPUT", usage.inputTokens(), timestamp);
        insertEvent(requestId, tenantId, "OUTPUT", usage.outputTokens(), timestamp);
    }

    public void fail(UUID requestId) {
        int updated = jdbc.sql("""
                UPDATE requests
                SET status = 'FAILED'
                WHERE id = :id AND status IN ('STARTED', 'UNKNOWN')
                """)
                .param("id", requestId)
                .update();

        if (updated != 1) {
            throw new IllegalStateException("Request cannot be failed: " + requestId);
        }
    }

    /**
     * Marks requests that have been STARTED for longer than {@code olderThan} as
     * UNKNOWN,
     * so a crash between the LLM call and saving its result is visible.
     *
     * @return the number of requests marked UNKNOWN
     */
    public int markStaleAsUnknown(Duration olderThan) {
        int updated = jdbc.sql("""
                UPDATE requests
                SET status = 'UNKNOWN'
                WHERE status = 'STARTED' AND started_at < now() - make_interval(secs => :seconds)
                """)
                .param("seconds", (int) olderThan.toSeconds())
                .update();
        return updated;
    }

    private void insertEvent(UUID requestId, long tenantId, String meter,
            long quantity, OffsetDateTime occurredAt) {
        jdbc.sql("""
                INSERT INTO usage_events
                    (request_id, tenant_id, meter, quantity, occurred_at, identifier)
                VALUES
                    (:requestId, :tenantId, :meter, :quantity, :occurredAt, :identifier)
                """)
                .param("requestId", requestId)
                .param("tenantId", tenantId)
                .param("meter", meter)
                .param("quantity", quantity)
                .param("occurredAt", occurredAt)
                .param("identifier", requestId + (meter.equals("INPUT") ? ":input" : ":output"))
                .update();
    }

    public TokenUsage getUsage(long tenantId, OffsetDateTime from, OffsetDateTime to) {
        return jdbc.sql("""
                SELECT COALESCE(SUM(quantity) FILTER (WHERE meter = 'INPUT'), 0)  AS input_tokens,
                       COALESCE(SUM(quantity) FILTER (WHERE meter = 'OUTPUT'), 0) AS output_tokens
                FROM usage_events
                WHERE tenant_id = :tenantId
                  AND occurred_at >= :from
                  AND occurred_at <  :to
                                """)
                .param("tenantId", tenantId)
                .param("from", from)
                .param("to", to)
                .query(TokenUsage.class)
                .single();
    }
}