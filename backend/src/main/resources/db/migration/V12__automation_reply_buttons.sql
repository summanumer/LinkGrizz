ALTER TABLE public.flow_nodes DROP CONSTRAINT flow_nodes_node_type_check;
ALTER TABLE public.flow_nodes ADD CONSTRAINT flow_nodes_node_type_check CHECK(node_type IN (
 'start','send_buttons','send_list','send_message','send_media','send_link_button','ask_question','ask_buttons',
 'collect_input','condition','set_tag','handoff','http_fetch','end'
));
CREATE TABLE public.bot_button_prompts (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), account_id uuid NOT NULL,
 channel_id uuid NOT NULL, flow_id uuid NOT NULL, flow_revision bigint NOT NULL,
 run_id uuid NOT NULL, recipient text NOT NULL CHECK(recipient ~ '^[0-9]{5,20}$'),
 node_key text NOT NULL, variables jsonb NOT NULL CHECK(jsonb_typeof(variables)='object'),
 status text NOT NULL DEFAULT 'queued' CHECK(status IN ('queued','open','consumed','cancelled')),
 provider_message_id text, started_at timestamptz, expires_at timestamptz NOT NULL,
 created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
 FOREIGN KEY(account_id,channel_id) REFERENCES public.channels(account_id,id),
 FOREIGN KEY(account_id,flow_id) REFERENCES public.flows(account_id,id),
 FOREIGN KEY(account_id,run_id) REFERENCES public.bot_runs(account_id,id),
 UNIQUE(channel_id,provider_message_id)
);
CREATE INDEX bot_button_prompts_recipient ON public.bot_button_prompts(account_id,channel_id,recipient,status);
CREATE INDEX bot_button_prompts_run ON public.bot_button_prompts(account_id,run_id);
CREATE INDEX bot_button_prompts_expiry ON public.bot_button_prompts(expires_at) WHERE status IN ('queued','open');
ALTER TABLE public.bot_button_prompts ENABLE ROW LEVEL SECURITY;
CREATE POLICY bot_button_prompts_read ON public.bot_button_prompts FOR SELECT USING(public.is_account_member(account_id));
GRANT SELECT ON public.bot_button_prompts TO wc_app;
GRANT SELECT,INSERT,UPDATE,DELETE ON public.bot_button_prompts TO wc_worker;
COMMENT ON TABLE public.bot_button_prompts IS 'Accepted single-use reply-button paths survive carry-on completion; pause, revision, channel and 24-hour validity apply.';
