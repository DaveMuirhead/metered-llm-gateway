package com.davemuirhead.metered_llm_gateway.spike;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.davemuirhead.metered_llm_gateway.stripe.MeteredPrice;
import com.davemuirhead.metered_llm_gateway.stripe.StripeCustomers;
import com.davemuirhead.metered_llm_gateway.stripe.StripeMeterEvents;
import com.davemuirhead.metered_llm_gateway.stripe.StripeMeters;
import com.davemuirhead.metered_llm_gateway.stripe.setup.DemoCustomer;
import com.stripe.model.Customer;
import com.stripe.model.billing.Meter;
import com.stripe.model.billing.MeterEvent;
import com.stripe.param.billing.MeterEventSummaryListParams;

@Component
@Profile("stripe-spike")
public class MeterEventSpike implements ApplicationRunner {

    private final StripeCustomers customers;
    private final StripeMeters meters;
    private final StripeMeterEvents meterEvents;
    private final DemoCustomer demoCustomer;

    public MeterEventSpike(StripeCustomers customers, StripeMeters meters, StripeMeterEvents meterEvents,
            DemoCustomer demoCustomer) {
        this.customers = customers;
        this.meters = meters;
        this.meterEvents = meterEvents;
        this.demoCustomer = demoCustomer;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        Optional<Customer> maybeCustomer = customers.find(demoCustomer.email());
        if (maybeCustomer.isEmpty()) {
            System.out.println(
                    "No customer found for email: " + demoCustomer.email() + ". Please run StripeSetup first.");
            return;
        }

        Optional<Meter> maybeInputMeter = meters.find(MeteredPrice.INPUT_TOKENS);
        if (maybeInputMeter.isEmpty()) {
            System.out.println(
                    "No meter found for price: " + MeteredPrice.INPUT_TOKENS + ". Please run StripeSetup first.");
            return;
        }

        Optional<Meter> maybeOutputMeter = meters.find(MeteredPrice.OUTPUT_TOKENS);
        if (maybeOutputMeter.isEmpty()) {
            System.out.println(
                    "No meter found for price: " + MeteredPrice.OUTPUT_TOKENS + ". Please run StripeSetup first.");
            return;
        }

        Customer customer = maybeCustomer.get();
        Meter inputMeter = maybeInputMeter.get();

        System.out.println("\n≡≡≡≡≡ Duplicate Identifier Test Results ≡≡≡≡≡");
        testDuplicateIdentifier(customer, inputMeter);

        System.out.println("\n≡≡≡≡≡ Summary Lag Test Results ≡≡≡≡≡");
        for (int i = 0; i < 5; i++) {
            EventSummaryLagResult result = testEventSummaryLag(customer, inputMeter);
            System.out.println("result[" + i + "]: " + result);
        }
    }

    /*
     * Investigate what Stripe returns when a duplicate `identifier` is sent
     * and how long it takes for events to show up in event summaries.
     */
    private void testDuplicateIdentifier(Customer customer, Meter meter) {

        String stripeCustomerId = customer.getId();
        MeteredPrice spec = MeteredPrice.INPUT_TOKENS;
        String identifier = "spike-dup-" + System.currentTimeMillis();
        Instant timestamp = Instant.now();
        long value_1 = 10L;
        long value_2 = 20L;

        sendEvent("original event", stripeCustomerId, spec, identifier, timestamp, value_1);
        sendEvent("duplicate event", stripeCustomerId, spec, identifier, timestamp, value_1);
        sendEvent("duplicate event with different value", stripeCustomerId, spec, identifier, timestamp, value_2);
    }

    private void sendEvent(String label, String stripeCustomerId, MeteredPrice spec, String identifier,
            Instant occurredAt, long value) {
        try {
            MeterEvent event = meterEvents.sendEvent(stripeCustomerId, spec, identifier, occurredAt, value);
            System.out.println(label + ": " + event);
        } catch (Exception e) {
            System.out.println(label + ": " + e.getMessage());
        }
    }

    private EventSummaryLagResult testEventSummaryLag(Customer customer, Meter meter) throws Exception {

        String stripeCustomerId = customer.getId();
        MeteredPrice spec = MeteredPrice.INPUT_TOKENS;
        String identifier = "spike-lag-" + System.currentTimeMillis();
        Instant timestamp = Instant.now();
        // For hourly granularity, start and end times must align with hour boundaries
        long windowStart = timestamp.minusSeconds(timestamp.getEpochSecond() % 3600).getEpochSecond();
        long windowEnd = windowStart + 3600;
        long value = 10L;

        // get the summary with and without grouping window so we can test whether using
        // a grouping window affects the lag
        BigDecimal beforeTotalNoWindow = meterEvents.summaryTotal(stripeCustomerId, meter, windowStart, windowEnd,
                null);
        BigDecimal beforeTotalHourWindow = meterEvents.summaryTotal(stripeCustomerId, meter, windowStart, windowEnd,
                MeterEventSummaryListParams.ValueGroupingWindow.HOUR);

        MeterEvent event = meterEvents.sendEvent(stripeCustomerId, spec, identifier, timestamp, value);
        long acceptedAt = System.nanoTime();

        // this is the value that we expect to see in the summary after sending the
        // event
        BigDecimal targetTotalNoWindow = beforeTotalNoWindow.add(BigDecimal.valueOf(value));
        BigDecimal targetTotalHourWindow = beforeTotalHourWindow.add(BigDecimal.valueOf(value));

        Double lagSecsNoWindow = null;
        Double lagSecsHourWindow = null;

        long deadline = acceptedAt + Duration.ofMinutes(10L).toNanos();
        while ((lagSecsNoWindow == null || lagSecsHourWindow == null) && System.nanoTime() < deadline) {
            Thread.sleep(Duration.ofSeconds(2).toMillis());

            if (lagSecsNoWindow == null) {
                BigDecimal afterTotalNoWindow = meterEvents.summaryTotal(stripeCustomerId, meter, windowStart,
                        windowEnd, null);
                if (afterTotalNoWindow.compareTo(targetTotalNoWindow) >= 0) {
                    lagSecsNoWindow = (System.nanoTime() - acceptedAt) / 1_000_000_000.0;
                }
            }

            if (lagSecsHourWindow == null) {
                BigDecimal afterTotalHourWindow = meterEvents.summaryTotal(stripeCustomerId, meter, windowStart,
                        windowEnd,
                        MeterEventSummaryListParams.ValueGroupingWindow.HOUR);
                if (afterTotalHourWindow.compareTo(targetTotalHourWindow) >= 0) {
                    lagSecsHourWindow = (System.nanoTime() - acceptedAt) / 1_000_000_000.0;
                }
            }
        }

        return new EventSummaryLagResult(lagSecsNoWindow, lagSecsHourWindow);
    }

    record EventSummaryLagResult(Double lagSecsNoWindow, Double lagSecsHourWindow) {
    }
}