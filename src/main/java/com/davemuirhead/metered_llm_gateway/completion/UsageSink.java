package com.davemuirhead.metered_llm_gateway.completion;

  public interface UsageSink {
      DeliveryResult send(UsageEvent event);
  }
