package com.davemuirhead.metered_llm_gateway.completion;

public sealed interface DeliveryResult {
    record Accepted() implements DeliveryResult {
    }

    record Retry(String reason) implements DeliveryResult {
    }

    record Dead(String error) implements DeliveryResult {
    }

    record AuthFailure(String error) implements DeliveryResult {
    }
}
