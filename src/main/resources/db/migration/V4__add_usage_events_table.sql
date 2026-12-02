CREATE TABLE usage_events (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id uuid NOT NULL REFERENCES requests (id),
    tenant_id bigint NOT NULL REFERENCES tenants (id),
    meter text NOT NULL CHECK (meter IN ('INPUT', 'OUTPUT')),
    quantity bigint NOT NULL CHECK (quantity >= 0),
    occurred_at timestamptz NOT NULL,
    identifier text NOT NULL UNIQUE,
    state text NOT NULL DEFAULT 'PENDING' CHECK (
        state IN (
            'PENDING',
            'ACCEPTED',
            'RETRY',
            'DEAD',
            'NEEDS_REVIEW'
        )
    ),
    attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    next_attempt_at timestamptz NOT NULL DEFAULT now(),
    last_error text,
    accepted_at timestamptz,
    UNIQUE (request_id, meter)
);

CREATE INDEX usage_events_tenant_time_idx ON usage_events (tenant_id, occurred_at);