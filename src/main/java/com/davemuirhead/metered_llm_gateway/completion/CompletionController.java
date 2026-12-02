package com.davemuirhead.metered_llm_gateway.completion;

import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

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
}
