package com.davemuirhead.metered_llm_gateway.completion;

import java.time.Instant;
import java.util.UUID;

public record UsageEvent(String identifier, String billingCustomerId, Meter meter,
        long value, Instant occurredAt, int attempts, UUID claimToken) {
}
