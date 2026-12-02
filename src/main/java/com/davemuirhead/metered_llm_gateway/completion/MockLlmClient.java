package com.davemuirhead.metered_llm_gateway.completion;

import java.util.StringTokenizer;

import org.springframework.stereotype.Component;

@Component
public class MockLlmClient implements LlmClient {

    private final MockLlmProperties properties;

    public MockLlmClient(MockLlmProperties properties) {
        this.properties = properties;
    }

    @Override
    public LlmResult complete(String model, String prompt) {
        simulateLatency();

        if (prompt.contains(properties.failureMarker())) {
            throw new LlmException("Simulated LLM failure");
        }

        String text = "Mock response to: " + prompt;
        return new LlmResult(text, new TokenUsage(countTokens(prompt), countTokens(text)));
    }

    private void simulateLatency() {
        try {
            Thread.sleep(properties.latency());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("Interrupted during LLM call", e);
        }
    }

    // Whitespace-separated words, not real model tokens
    private static long countTokens(String text) {
        return new StringTokenizer(text).countTokens();
    }
}
