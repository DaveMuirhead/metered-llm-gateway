package com.davemuirhead.metered_llm_gateway.completion;

import java.time.OffsetDateTime;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.davemuirhead.metered_llm_gateway.tenant.ApiKeyAuthenticator;

import jakarta.validation.Valid;

@RestController
public class CompletionController {

    private final ApiKeyAuthenticator authenticator;
    private final CompletionService completionService;

    public CompletionController(ApiKeyAuthenticator authenticator,
            CompletionService completionService) {
        this.authenticator = authenticator;
        this.completionService = completionService;
    }

    @PostMapping("/v1/completions")
    public CompletionResponse create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody CompletionRequest request) {
        long tenantId = authenticator.authenticate(authorization);
        return completionService.complete(tenantId, request);
    }

    @GetMapping("/v1/usage")
    public UsageRecord getUsage(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to) {
        if (!from.isBefore(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "'from' must be before 'to'");
        }
        long tenantId = authenticator.authenticate(authorization);
        return completionService.getUsage(tenantId, from, to);
    }
}
