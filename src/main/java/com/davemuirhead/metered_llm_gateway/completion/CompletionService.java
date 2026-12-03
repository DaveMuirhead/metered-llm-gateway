package com.davemuirhead.metered_llm_gateway.completion;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.stereotype.Service;

@Service
public class CompletionService {
    private final LlmClient llmClient;
    private final UsageLedger ledger;

    public CompletionService(LlmClient llmClient, UsageLedger usageLedger) {
        this.llmClient = llmClient;
        this.ledger = usageLedger;
    }

    public CompletionResponse complete(long tenantId, CompletionRequest request) {
        UUID requestId = UUID.randomUUID();
        ledger.start(requestId, tenantId, request.model());

        LlmResult result;
        try {
            result = llmClient.complete(request.model(), request.prompt());
        } catch (LlmException e) {
            ledger.fail(requestId);
            throw e;
        }

        ledger.complete(requestId, result.usage(), Instant.now());

        return new CompletionResponse(
                requestId, request.model(), result.text(),
                result.usage().inputTokens(), result.usage().outputTokens());
    }

    public UsageRecord getUsage(long tenantId, OffsetDateTime from, OffsetDateTime to) {
        TokenUsage usage = ledger.getUsage(tenantId, from, to);
        return new UsageRecord(from, to, usage.inputTokens(), usage.outputTokens());
    }
}
