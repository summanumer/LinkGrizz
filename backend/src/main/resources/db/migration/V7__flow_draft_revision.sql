-- Draft editing uses optimistic concurrency; existing graph/storage/RLS is reused.
ALTER TABLE public.flows ADD COLUMN revision bigint NOT NULL DEFAULT 0 CHECK (revision >= 0);
CREATE INDEX idx_flows_workspace_updated ON public.flows(account_id, updated_at DESC, id);
