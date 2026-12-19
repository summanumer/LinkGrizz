-- Public metadata remains in channels; member reads never need credential access.
ALTER TABLE public.channels
    ADD COLUMN display_address text,
    ADD COLUMN connection_status text NOT NULL DEFAULT 'unknown',
    ADD COLUMN last_checked_at timestamptz,
    ADD COLUMN last_connection_error text,
    ADD COLUMN revision bigint NOT NULL DEFAULT 0,
    ADD CONSTRAINT channels_connection_status_check CHECK (connection_status IN ('unknown','valid','invalid')),
    ADD CONSTRAINT channels_revision_check CHECK (revision >= 0);
ALTER TABLE public.whatsapp_config ADD COLUMN meta_app_id text;
COMMENT ON COLUMN public.channels.connection_status IS 'Credential validity only; not proof of registration, webhook delivery or messaging readiness.';
COMMENT ON COLUMN public.channels.revision IS 'Optimistic concurrency version for slow provider checks and channel updates.';
COMMENT ON COLUMN public.whatsapp_config.meta_app_id IS 'App identity verified using Meta token inspection; legacy rows must replace/verify their token before use.';
