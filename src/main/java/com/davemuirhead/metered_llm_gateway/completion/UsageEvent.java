package com.davemuirhead.metered_llm_gateway.completion;

import java.time.Instant;

public record UsageEvent(String identifier, String billingCustomerId, Meter meter,
                         long value, Instant occurredAt, int attempts) {}
