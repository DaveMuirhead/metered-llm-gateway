package com.davemuirhead.metered_llm_gateway.completion;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "mock-llm")
public record MockLlmProperties(
        @NotNull @DefaultValue("0ms") Duration latency,
        @NotBlank @DefaultValue("[fail]") String failureMarker) {
}
