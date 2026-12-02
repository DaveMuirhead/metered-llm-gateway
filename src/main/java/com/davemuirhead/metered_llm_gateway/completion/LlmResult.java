package com.davemuirhead.metered_llm_gateway.completion;

public record LlmResult(String text, TokenUsage usage) {

}
