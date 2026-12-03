package com.davemuirhead.metered_llm_gateway.completion;

public enum Meter {
    INPUT("input"),
    OUTPUT("output");

    private final String identifierSuffix;

    Meter(String identifierSuffix) {
        this.identifierSuffix = identifierSuffix;
    }

    public String identifierSuffix() {
        return identifierSuffix;
    }
}
