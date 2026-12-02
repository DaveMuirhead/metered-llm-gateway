package com.davemuirhead.metered_llm_gateway.completion;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Settings for marking abandoned STARTED requests as UNKNOWN.
 *
 * @param enabled   whether the scheduled cleanup runs
 * @param threshold how long a request can stay STARTED before it is marked UNKNOWN;
 *                  keep this well above the longest expected LLM call
 * @param interval  delay between the end of one cleanup run and the start of the next
 */
@Validated
@ConfigurationProperties(prefix = "stale-requests")
public record StaleRequestProperties(
        @DefaultValue("true") boolean enabled,
        @NotNull @DefaultValue("5m") Duration threshold,
        @NotNull @DefaultValue("1m") Duration interval) {
}
