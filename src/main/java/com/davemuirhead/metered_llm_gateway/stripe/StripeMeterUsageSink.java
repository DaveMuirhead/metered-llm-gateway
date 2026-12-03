package com.davemuirhead.metered_llm_gateway.stripe;

import org.springframework.stereotype.Component;

import com.davemuirhead.metered_llm_gateway.completion.DeliveryResult;
import com.davemuirhead.metered_llm_gateway.completion.Meter;
import com.davemuirhead.metered_llm_gateway.completion.UsageEvent;
import com.davemuirhead.metered_llm_gateway.completion.UsageSink;
import com.stripe.exception.ApiConnectionException;
import com.stripe.exception.StripeException;

@Component
public class StripeMeterUsageSink implements UsageSink {

    private final StripeMeterEvents meterEvents;

    public StripeMeterUsageSink(StripeMeterEvents meterEvents) {
        this.meterEvents = meterEvents;
    }

    @Override
    public DeliveryResult send(UsageEvent event) {
        try {
            meterEvents.sendEvent(event.billingCustomerId(), priceFor(event.meter()),
                    event.identifier(), event.occurredAt(), event.value());
            return new DeliveryResult.Accepted();
        } catch (StripeException e) {
            return classify(e); // ← the outcome table lives here
        }
    }

    static DeliveryResult classify(StripeException e) {
        if (e instanceof ApiConnectionException) {
            return new DeliveryResult.Retry("connection error: " + e.getMessage());
        }

        Integer status = e.getStatusCode();
        return switch (status) {
            case null -> new DeliveryResult.Dead("no status: " + e.getMessage());
            case 400 -> isDuplicateIdentifier(e)
                    ? new DeliveryResult.Accepted()
                    : new DeliveryResult.Dead(e.getMessage());
            case 401, 403 -> new DeliveryResult.AuthFailure(e.getMessage());
            case 429 -> new DeliveryResult.Retry("rate limited");
            default -> status >= 500
                    ? new DeliveryResult.Retry("server error " + status)
                    : new DeliveryResult.Dead(status + ": " + e.getMessage());
        };
    }

    static boolean isDuplicateIdentifier(StripeException e) {
        return e.getMessage() != null && e.getMessage().startsWith("An event already exists with identifier");
    }

    private MeteredPrice priceFor(Meter meter) throws StripeException {
        return switch (meter) {
            case INPUT -> MeteredPrice.INPUT_TOKENS;
            case OUTPUT -> MeteredPrice.OUTPUT_TOKENS;
        };
    }
}
