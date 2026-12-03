package com.davemuirhead.metered_llm_gateway.completion;

import java.time.OffsetDateTime;

public record UsageRecord(
        OffsetDateTime from,
        OffsetDateTime to,
        long inputTokens,
        long outputTokens) {
}
