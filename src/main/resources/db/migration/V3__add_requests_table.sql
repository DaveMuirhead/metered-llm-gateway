CREATE TABLE requests (
    id uuid PRIMARY KEY,
    tenant_id bigint NOT NULL REFERENCES tenants (id),
    model text NOT NULL,
    status text NOT NULL CHECK (
        status IN ('STARTED', 'COMPLETED', 'FAILED', 'UNKNOWN')
    ),
    input_tokens bigint CHECK (input_tokens >= 0),
    output_tokens bigint CHECK (output_tokens >= 0),
    started_at timestamptz NOT NULL DEFAULT now(),
    completed_at timestamptz,
    CHECK (
        status <> 'COMPLETED'
        OR (
            input_tokens IS NOT NULL
            AND output_tokens IS NOT NULL
            AND completed_at IS NOT NULL
        )
    )
);

CREATE INDEX requests_stale_idx ON requests (started_at)
WHERE
    status = 'STARTED';