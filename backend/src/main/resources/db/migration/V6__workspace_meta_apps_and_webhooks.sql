-- Manual workspace app ownership. A Meta app has one default callback, so do not
-- duplicate a manually configured app across tenants. Shared platform onboarding
-- is a distinct future model, not copied workspace app secrets.
ALTER TABLE public.channels ADD COLUMN provider_display_name text;
CREATE TABLE public.meta_app_configs (
    account_id uuid PRIMARY KEY REFERENCES public.accounts(id) ON DELETE CASCADE,
    integration_id uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,
    app_id text NOT NULL UNIQUE CHECK (app_id ~ '^[0-9]{1,40}$'),
    app_secret text NOT NULL,
    verify_token text NOT NULL,
    public_base_url text,
    revision bigint NOT NULL DEFAULT 0 CHECK (revision >= 0),
    verified_at timestamptz,
    last_event_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE(account_id, integration_id)
);
CREATE TRIGGER set_updated_at BEFORE UPDATE ON public.meta_app_configs
    FOR EACH ROW EXECUTE FUNCTION public.update_updated_at_column();
ALTER TABLE public.meta_app_configs ENABLE ROW LEVEL SECURITY;
CREATE POLICY meta_app_admin ON public.meta_app_configs FOR ALL
    USING (public.is_account_member(account_id,'admin'::public.account_role_enum))
    WITH CHECK (public.is_account_member(account_id,'admin'::public.account_role_enum));
GRANT SELECT,INSERT,UPDATE,DELETE ON public.meta_app_configs TO wc_app,wc_worker;

-- Owner-executed, explicitly membership-filtered safe projection; no ciphertext.
CREATE VIEW public.meta_app_status WITH (security_barrier=true) AS
SELECT account_id,integration_id,app_id,public_base_url,revision,verified_at,last_event_at
FROM public.meta_app_configs WHERE public.is_account_member(account_id);
GRANT SELECT ON public.meta_app_status TO wc_app,wc_worker;

CREATE TABLE public.meta_webhook_events (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id uuid NOT NULL,
    integration_id uuid NOT NULL,
    body_sha256 text NOT NULL CHECK (body_sha256 ~ '^[a-f0-9]{64}$'),
    payload jsonb NOT NULL,
    received_at timestamptz NOT NULL DEFAULT now(),
    processing_status text NOT NULL DEFAULT 'pending' CHECK (processing_status IN ('pending','processed','failed')),
    FOREIGN KEY(account_id,integration_id) REFERENCES public.meta_app_configs(account_id,integration_id) ON DELETE CASCADE,
    UNIQUE(integration_id,body_sha256)
);
CREATE INDEX meta_webhook_events_account_received_idx ON public.meta_webhook_events(account_id,received_at DESC);
ALTER TABLE public.meta_webhook_events ENABLE ROW LEVEL SECURITY;
-- Only the reviewed signed-webhook/worker adapter receives raw payload privileges.
GRANT SELECT,INSERT,UPDATE,DELETE ON public.meta_webhook_events TO wc_worker;
COMMENT ON TABLE public.meta_webhook_events IS 'Durable signed raw event inbox. Acknowledgement is not Inbox/conversation processing. Exact-body retries deduplicate; semantic provider event deduplication belongs to the future processor.';
