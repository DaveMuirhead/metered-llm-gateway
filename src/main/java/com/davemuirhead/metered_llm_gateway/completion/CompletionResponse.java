package com.davemuirhead.metered_llm_gateway.completion;

import java.util.UUID;

public record CompletionResponse(UUID id, String model, String text, long inputTokens, long outputTokens) {
}