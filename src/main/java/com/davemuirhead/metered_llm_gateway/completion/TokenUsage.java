package com.davemuirhead.metered_llm_gateway.completion;

public record TokenUsage(long inputTokens, long outputTokens) {
    public TokenUsage {
        if (inputTokens < 0 || outputTokens < 0) {
            throw new IllegalArgumentException("Token counts cannot be negative");
        }
    }
}
