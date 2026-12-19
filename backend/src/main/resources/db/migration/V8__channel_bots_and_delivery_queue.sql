-- One bot can run on several explicitly chosen numbers, all within its workspace.
ALTER TABLE public.flows ADD CONSTRAINT flows_account_id_id_key UNIQUE(account_id,id);
ALTER TABLE public.flows ADD COLUMN activated_at timestamptz;
-- Prior definitions have no explicit number assignment and must be reviewed first.
UPDATE public.flows SET status='draft',revision=revision+1 WHERE status='active';
CREATE TABLE public.flow_channels (
  account_id uuid NOT NULL,
  flow_id uuid NOT NULL,
  channel_id uuid NOT NULL,
  PRIMARY KEY(flow_id,channel_id),
  FOREIGN KEY(account_id,flow_id) REFERENCES public.flows(account_id,id) ON DELETE CASCADE,
  FOREIGN KEY(account_id,channel_id) REFERENCES public.channels(account_id,id)
);
CREATE INDEX flow_channels_channel_idx ON public.flow_channels(account_id,channel_id,flow_id);
ALTER TABLE public.flow_channels ENABLE ROW LEVEL SECURITY;
CREATE POLICY flow_channels_read ON public.flow_channels FOR SELECT USING(public.is_account_member(account_id));
CREATE POLICY flow_channels_write ON public.flow_channels FOR ALL
  USING(public.is_account_member(account_id,'agent'::public.account_role_enum))
  WITH CHECK(public.is_account_member(account_id,'agent'::public.account_role_enum));
GRANT SELECT,INSERT,UPDATE,DELETE ON public.flow_channels TO wc_app,wc_worker;
-- Agents may author bots without gaining access to encrypted provider credentials.
CREATE VIEW public.bot_channel_targets WITH (security_barrier=true) AS
SELECT w.account_id,w.channel_id,w.phone_number_id,w.waba_id
FROM public.whatsapp_config w WHERE public.is_account_member(w.account_id);
GRANT SELECT ON public.bot_channel_targets TO wc_app,wc_worker;

CREATE TABLE public.bot_inbound_messages (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  account_id uuid NOT NULL,
  channel_id uuid NOT NULL,
  provider_message_id text NOT NULL CHECK(length(provider_message_id) BETWEEN 1 AND 500),
  sender text NOT NULL CHECK(sender ~ '^[0-9]{5,20}$'),
  message_at timestamptz NOT NULL,
  received_at timestamptz NOT NULL DEFAULT now(),
  UNIQUE(channel_id,provider_message_id),
  UNIQUE(account_id,channel_id,id),
  FOREIGN KEY(account_id,channel_id) REFERENCES public.channels(account_id,id)
);
CREATE INDEX bot_inbound_sender_idx ON public.bot_inbound_messages(channel_id,sender,received_at);
ALTER TABLE public.bot_inbound_messages ENABLE ROW LEVEL SECURITY;
GRANT SELECT,INSERT,UPDATE,DELETE ON public.bot_inbound_messages TO wc_worker;

CREATE TABLE public.bot_deliveries (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  account_id uuid NOT NULL,
  channel_id uuid NOT NULL,
  flow_id uuid NOT NULL,
  flow_revision bigint NOT NULL,
  inbound_id uuid NOT NULL UNIQUE,
  recipient text NOT NULL CHECK(recipient ~ '^[0-9]{5,20}$'),
  message_at timestamptz NOT NULL,
  messages jsonb NOT NULL CHECK(jsonb_typeof(messages)='array' AND jsonb_array_length(messages) BETWEEN 1 AND 50),
  next_index integer NOT NULL DEFAULT 0 CHECK(next_index>=0),
  status text NOT NULL DEFAULT 'pending' CHECK(status IN ('pending','sending','sent','failed','uncertain','skipped')),
  provider_ids jsonb NOT NULL DEFAULT '[]'::jsonb,
  last_error text,
  created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
  updated_at timestamptz NOT NULL DEFAULT clock_timestamp(),
  FOREIGN KEY(account_id,channel_id,inbound_id) REFERENCES public.bot_inbound_messages(account_id,channel_id,id),
  FOREIGN KEY(account_id,flow_id) REFERENCES public.flows(account_id,id),
  FOREIGN KEY(account_id,channel_id) REFERENCES public.channels(account_id,id)
);
CREATE INDEX bot_deliveries_queue_idx ON public.bot_deliveries(created_at,id) WHERE status='pending';
CREATE INDEX bot_deliveries_flow_idx ON public.bot_deliveries(account_id,flow_id,created_at DESC);
CREATE INDEX bot_deliveries_recipient_idx ON public.bot_deliveries(channel_id,recipient,created_at,id) WHERE status IN ('pending','sending');
ALTER TABLE public.bot_deliveries ENABLE ROW LEVEL SECURITY;
CREATE POLICY bot_deliveries_read ON public.bot_deliveries FOR SELECT USING(public.is_account_member(account_id));
GRANT SELECT ON public.bot_deliveries TO wc_app;
GRANT SELECT,INSERT,UPDATE,DELETE ON public.bot_deliveries TO wc_worker;
CREATE INDEX meta_webhook_pending_idx ON public.meta_webhook_events(received_at,id) WHERE processing_status='pending';
-- Do not replay the backlog collected before bot execution existed.
UPDATE public.meta_webhook_events SET processing_status='processed' WHERE processing_status='pending';
COMMENT ON TABLE public.flow_channels IS 'Explicit tenant-checked bot-to-channel assignments. Existing unassigned drafts need operator selection.';
COMMENT ON TABLE public.bot_inbound_messages IS 'Semantic per-number message deduplication and first-message history since bot processing was enabled. No access tokens stored.';
COMMENT ON TABLE public.bot_deliveries IS 'Durable reply snapshot and cursor. Uncertain sends are never retried automatically; sent means Meta accepted, not delivered.';
