package com.davemuirhead.metered_llm_gateway.tenant;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class ApiKeyAuthenticator {

    private static final String BEARER = "Bearer ";

    private final JdbcClient jdbc;

    public ApiKeyAuthenticator(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Returns the tenant ID for a valid Authorization header. */
    public long authenticate(String authorization) {
        String apiKey = bearerToken(authorization);

        TenantAccess tenant = jdbc.sql("""
                SELECT id, access_status
                FROM tenants
                WHERE api_key_hash = :hash
                """)
                .param("hash", hash(apiKey))
                .query(TenantAccess.class)
                .optional()
                .orElseThrow(ApiKeyAuthenticator::unauthorized);

        if (!"ACTIVE".equals(tenant.accessStatus())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tenant access is suspended");
        }
        return tenant.id();
    }

    public static String hash(String apiKey) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(apiKey.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    private static String bearerToken(String authorization) {
        if (authorization == null
                || !authorization.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            throw unauthorized();
        }
        String token = authorization.substring(BEARER.length()).strip();
        if (token.isEmpty()) {
            throw unauthorized();
        }
        return token;
    }

    private static ResponseStatusException unauthorized() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing or invalid API key");
    }

    record TenantAccess(long id, String accessStatus) {}
}