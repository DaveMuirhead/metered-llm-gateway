package com.davemuirhead.metered_llm_gateway.completion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Periodically marks abandoned STARTED requests as UNKNOWN.
 *
 * <p>Scheduling is enabled here, rather than on the application class, so that turning this
 * job off also stops the scheduler thread, for example under the Stripe command profiles.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(prefix = "stale-requests", name = "enabled", havingValue = "true", matchIfMissing = true)
public class StaleRequestCleanup {

    private static final Logger log = LoggerFactory.getLogger(StaleRequestCleanup.class);

    private final UsageLedger ledger;
    private final StaleRequestProperties properties;

    public StaleRequestCleanup(UsageLedger ledger, StaleRequestProperties properties) {
        this.ledger = ledger;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${stale-requests.interval:1m}")
    void markStaleRequests() {
        int marked = ledger.markStaleAsUnknown(properties.threshold());
        if (marked > 0) {
            log.warn("Marked {} stale request(s) as UNKNOWN; usage for these may be unbilled", marked);
        }
    }
}
