package com.davemuirhead.metered_llm_gateway.completion;

import jakarta.validation.constraints.NotBlank;

public record CompletionRequest(@NotBlank String model, @NotBlank String prompt) {
}