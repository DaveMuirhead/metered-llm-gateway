package com.davemuirhead.metered_llm_gateway.stripe;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.SocketTimeoutException;

import org.junit.jupiter.api.Test;

import com.davemuirhead.metered_llm_gateway.completion.DeliveryResult;
import com.stripe.exception.ApiConnectionException;
import com.stripe.exception.ApiException;
import com.stripe.exception.AuthenticationException;
import com.stripe.exception.InvalidRequestException;
import com.stripe.exception.PermissionException;
import com.stripe.exception.RateLimitException;

public class StripeMeterUsageSinkTests {

    @Test
    void duplicateIdentifierIsAccepted() {
        var e = new InvalidRequestException(
                "An event already exists with identifier abc:input", null, "req_1", null, 400, null);

        assertThat(StripeMeterUsageSink.classify(e)).isEqualTo(new DeliveryResult.Accepted());
    }

    @Test
    void other400IsDead() {
        // 400 but not a duplicate identifier
        var e = new InvalidRequestException("Missing required param: payload", "payload", "req_1", null, 400, null);

        assertThat(StripeMeterUsageSink.classify(e)).isInstanceOf(DeliveryResult.Dead.class);
    }

    @Test
    void connectionErrorIsRetried() {
        var e = new ApiConnectionException("Read timed out", new SocketTimeoutException());

        assertThat(StripeMeterUsageSink.classify(e)).isInstanceOf(DeliveryResult.Retry.class);
    }

    @Test
    void authenticationExceptionIsAuthFailure() {
        var e = new AuthenticationException("Invalid API Key", "req_1", null, 401);

        assertThat(StripeMeterUsageSink.classify(e)).isInstanceOf(DeliveryResult.AuthFailure.class);
    }

    @Test
    void permissionExceptionIsAuthFailure() {
        var e = new PermissionException("Not allowed", "req_1", null, 403);
        assertThat(StripeMeterUsageSink.classify(e)).isInstanceOf(DeliveryResult.AuthFailure.class);
    }

    @Test
    void rateLimitIsRetried() {
        var e = new RateLimitException("Too many requests", null, "req_1", null, 429, null);
        assertThat(StripeMeterUsageSink.classify(e)).isInstanceOf(DeliveryResult.Retry.class);
    }

    @Test
    void serverErrorIsRetried() {
        var e = new ApiException("Internal error", "req_1", null, 500, null);
        assertThat(StripeMeterUsageSink.classify(e)).isInstanceOf(DeliveryResult.Retry.class);
    }

    @Test
    void other4xxIsDead() {
        var e = new InvalidRequestException("No such meter", null, "req_1", null, 404, null);
        assertThat(StripeMeterUsageSink.classify(e)).isInstanceOf(DeliveryResult.Dead.class);
    }

    @Test
    void noStatusIsDead() {
        var e = new ApiException("Unexpected", null, null, null, null);
        assertThat(StripeMeterUsageSink.classify(e)).isInstanceOf(DeliveryResult.Dead.class);
    }

}
