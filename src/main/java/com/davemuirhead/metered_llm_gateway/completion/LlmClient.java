package com.davemuirhead.metered_llm_gateway.completion;

public interface LlmClient {
    LlmResult complete(String model, String prompt);
}
