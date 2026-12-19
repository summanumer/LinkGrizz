-- Durable HTTP execution: no external network I/O inside a database transaction.
ALTER TABLE public.flow_nodes DROP CONSTRAINT flow_nodes_node_type_check;
ALTER TABLE public.flow_nodes ADD CONSTRAINT flow_nodes_node_type_check CHECK(node_type IN ('start','send_buttons','send_list','send_message','send_media','send_link_button','ask_question','ask_buttons','http_request','collect_input','condition','set_tag','handoff','http_fetch','end'));
ALTER TABLE public.bot_deliveries DROP CONSTRAINT bot_deliveries_inbound_id_key;
ALTER TABLE public.bot_deliveries ADD COLUMN segment_key text NOT NULL DEFAULT '';
ALTER TABLE public.bot_deliveries ADD CONSTRAINT bot_deliveries_segment_key UNIQUE(inbound_id,segment_key);
CREATE TABLE public.bot_http_signing_keys (
 account_id uuid PRIMARY KEY REFERENCES public.accounts(id), current_secret text NOT NULL,
 previous_secret text, previous_until timestamptz, created_at timestamptz NOT NULL DEFAULT clock_timestamp()
);
ALTER TABLE public.bot_http_signing_keys ENABLE ROW LEVEL SECURITY;
GRANT SELECT,INSERT,UPDATE,DELETE ON public.bot_http_signing_keys TO wc_worker;
CREATE TABLE public.bot_http_calls (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(), account_id uuid NOT NULL, flow_id uuid NOT NULL,
 flow_revision bigint NOT NULL,node_key text NOT NULL,run_id uuid,channel_id uuid,inbound_id uuid,
 recipient text,actor_id uuid,contact_id uuid,test boolean NOT NULL DEFAULT false,
 status text NOT NULL DEFAULT 'pending' CHECK(status IN ('pending','sending','success','failure','uncertain','cancelled')),
 method text NOT NULL,address text NOT NULL DEFAULT '',snapshot text,preview text,preview_until timestamptz,
 attempts int NOT NULL DEFAULT 0 CHECK(attempts BETWEEN 0 AND 2),duration_ms bigint,http_status int,error text,
 mappings jsonb NOT NULL DEFAULT '[]'::jsonb,attempt_results jsonb NOT NULL DEFAULT '[]'::jsonb,
 available_at timestamptz NOT NULL DEFAULT clock_timestamp(),started_at timestamptz,
 created_at timestamptz NOT NULL DEFAULT clock_timestamp(),updated_at timestamptz NOT NULL DEFAULT clock_timestamp(),
 FOREIGN KEY(account_id,flow_id) REFERENCES public.flows(account_id,id),
 FOREIGN KEY(account_id,run_id) REFERENCES public.bot_runs(account_id,id),
 FOREIGN KEY(account_id,channel_id) REFERENCES public.channels(account_id,id),
 FOREIGN KEY(account_id,channel_id,inbound_id) REFERENCES public.bot_inbound_messages(account_id,channel_id,id),
 FOREIGN KEY(account_id,contact_id) REFERENCES public.contacts(account_id,id),
 FOREIGN KEY(actor_id) REFERENCES identity.users(id),
 CHECK((test AND run_id IS NULL AND actor_id IS NOT NULL) OR (NOT test AND run_id IS NOT NULL AND channel_id IS NOT NULL AND inbound_id IS NOT NULL AND recipient IS NOT NULL)),
 UNIQUE(account_id,id), UNIQUE(run_id,node_key)
);
CREATE INDEX bot_http_calls_queue ON public.bot_http_calls(available_at,created_at,id) WHERE status='pending';
CREATE INDEX bot_http_calls_flow ON public.bot_http_calls(account_id,flow_id,created_at DESC,id DESC);
CREATE INDEX bot_http_calls_run ON public.bot_http_calls(account_id,run_id);
ALTER TABLE public.bot_http_calls ENABLE ROW LEVEL SECURITY;
GRANT SELECT,INSERT,UPDATE,DELETE ON public.bot_http_calls TO wc_worker;
-- Session APIs authorize membership then use narrow worker-backed services. No ciphertext grants to wc_app.
COMMENT ON TABLE public.bot_http_calls IS 'HTTP request snapshots are encrypted and cleared on completion. Interrupted sends are never silently replayed.';
