package com.davemuirhead.metered_llm_gateway.completion;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class CompletionExceptionHandler {

    @ExceptionHandler(LlmException.class)
    ProblemDetail llmFailed(LlmException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "The model request failed");
    }
}