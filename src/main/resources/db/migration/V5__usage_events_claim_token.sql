ALTER TABLE usage_events ADD COLUMN claim_token uuid;

CREATE INDEX usage_events_claimable_idx ON usage_events (occurred_at)
    WHERE state IN ('PENDING', 'RETRY');