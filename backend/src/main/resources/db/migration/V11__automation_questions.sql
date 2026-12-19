-- Durable, per-number/customer conversations. Existing flow definitions are retained.
ALTER TABLE public.flow_nodes DROP CONSTRAINT flow_nodes_node_type_check;
ALTER TABLE public.flow_nodes ADD CONSTRAINT flow_nodes_node_type_check CHECK(node_type IN (
 'start','send_buttons','send_list','send_message','send_media','send_link_button','ask_question',
 'collect_input','condition','set_tag','handoff','http_fetch','end'
));
CREATE TABLE public.bot_runs (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), account_id uuid NOT NULL,
 channel_id uuid NOT NULL, flow_id uuid NOT NULL, flow_revision bigint NOT NULL,
 recipient text NOT NULL CHECK(recipient ~ '^[0-9]{5,20}$'),
 node_key text NOT NULL, variables jsonb NOT NULL DEFAULT '{}'::jsonb CHECK(jsonb_typeof(variables)='object'),
 status text NOT NULL CHECK(status IN ('running','asking','waiting','completed','cancelled','failed')),
 waiting_since timestamptz, expires_at timestamptz NOT NULL, prompt_provider_id text,
 created_at timestamptz NOT NULL DEFAULT clock_timestamp(), updated_at timestamptz NOT NULL DEFAULT clock_timestamp(),
 UNIQUE(account_id,id),
 FOREIGN KEY(account_id,channel_id) REFERENCES public.channels(account_id,id),
 FOREIGN KEY(account_id,flow_id) REFERENCES public.flows(account_id,id)
);
CREATE UNIQUE INDEX bot_runs_live_recipient ON public.bot_runs(account_id,channel_id,recipient) WHERE status IN ('running','asking','waiting');
CREATE INDEX bot_runs_live_expiry ON public.bot_runs(expires_at) WHERE status IN ('running','asking','waiting');
ALTER TABLE public.bot_runs ENABLE ROW LEVEL SECURITY;
CREATE POLICY bot_runs_read ON public.bot_runs FOR SELECT USING(public.is_account_member(account_id));
GRANT SELECT ON public.bot_runs TO wc_app;
GRANT SELECT,INSERT,UPDATE,DELETE ON public.bot_runs TO wc_worker;
ALTER TABLE public.bot_deliveries ADD COLUMN run_id uuid;
ALTER TABLE public.bot_deliveries ADD CONSTRAINT bot_deliveries_run_fk FOREIGN KEY(account_id,run_id) REFERENCES public.bot_runs(account_id,id);
CREATE INDEX bot_deliveries_run_idx ON public.bot_deliveries(run_id) WHERE run_id IS NOT NULL;
COMMENT ON TABLE public.bot_runs IS 'Durable question wait and run-local variables; waiting arms only after Meta acceptance. Scoped by workspace, channel and recipient.';
