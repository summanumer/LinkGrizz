-- CP07 extension: workspace-owned channels, WhatsApp first.
-- Existing config IDs and secret ciphertext are preserved. No automatic/default
-- channel is created for an empty workspace. Future providers get separate details.
CREATE TABLE public.channels (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id uuid NOT NULL REFERENCES public.accounts(id) ON DELETE CASCADE,
    channel_type text NOT NULL,
    name text NOT NULL,
    enabled boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT channels_type_format CHECK (channel_type ~ '^[a-z][a-z0-9_]{0,49}$'),
    CONSTRAINT channels_name_format CHECK (length(btrim(name)) BETWEEN 1 AND 100),
    CONSTRAINT channels_account_id_id_key UNIQUE (account_id, id),
    CONSTRAINT channels_account_id_id_type_key UNIQUE (account_id, id, channel_type)
);
CREATE INDEX channels_account_type_idx ON public.channels(account_id, channel_type);
CREATE TRIGGER set_updated_at BEFORE UPDATE ON public.channels
    FOR EACH ROW EXECUTE FUNCTION public.update_updated_at_column();

INSERT INTO public.channels(id, account_id, channel_type, name, created_at, updated_at)
SELECT id, account_id, 'whatsapp', 'WhatsApp ' || left(phone_number_id, 80),
       coalesce(created_at, now()), coalesce(updated_at, now())
FROM public.whatsapp_config;

-- Historical records without credentials still need an explicit routing identity.
-- These placeholders are disabled; future setup must explicitly connect a number.
INSERT INTO public.channels(account_id, channel_type, name, enabled)
SELECT legacy.account_id, 'whatsapp', 'Legacy WhatsApp (not connected)', false
FROM (
    SELECT account_id FROM public.conversations
    UNION SELECT account_id FROM public.broadcasts
) legacy
WHERE NOT EXISTS (SELECT 1 FROM public.channels c WHERE c.account_id = legacy.account_id);

ALTER TABLE public.whatsapp_config
    ADD COLUMN channel_id uuid,
    ADD COLUMN channel_type text GENERATED ALWAYS AS ('whatsapp'::text) STORED;
UPDATE public.whatsapp_config SET channel_id = id;
ALTER TABLE public.whatsapp_config
    ALTER COLUMN channel_id SET NOT NULL,
    DROP CONSTRAINT whatsapp_config_account_id_key,
    ADD CONSTRAINT whatsapp_config_channel_id_key UNIQUE (channel_id),
    ADD CONSTRAINT whatsapp_config_channel_fkey
        FOREIGN KEY (account_id, channel_id, channel_type)
        REFERENCES public.channels(account_id, id, channel_type) ON DELETE CASCADE;

ALTER TABLE public.conversations ADD COLUMN channel_id uuid;
ALTER TABLE public.broadcasts ADD COLUMN channel_id uuid;
-- At this point the old one-config-per-account constraint guarantees one parent
-- channel per previously configured account; legacy placeholders are also unique.
UPDATE public.conversations v SET channel_id = c.id FROM public.channels c WHERE c.account_id = v.account_id;
UPDATE public.broadcasts b SET channel_id = c.id FROM public.channels c WHERE c.account_id = b.account_id;

ALTER TABLE public.contacts ADD CONSTRAINT contacts_account_id_id_key UNIQUE (account_id, id);
ALTER TABLE public.conversations
    ALTER COLUMN channel_id SET NOT NULL,
    ADD CONSTRAINT conversations_channel_fkey FOREIGN KEY (account_id, channel_id)
        REFERENCES public.channels(account_id, id),
    ADD CONSTRAINT conversations_account_contact_fkey FOREIGN KEY (account_id, contact_id)
        REFERENCES public.contacts(account_id, id) ON DELETE CASCADE;
DROP INDEX public.idx_conversations_account_contact;
CREATE UNIQUE INDEX conversations_account_channel_contact_key
    ON public.conversations(account_id, channel_id, contact_id);
CREATE INDEX conversations_account_channel_recent_idx
    ON public.conversations(account_id, channel_id, last_message_at DESC);
ALTER TABLE public.broadcasts
    ALTER COLUMN channel_id SET NOT NULL,
    ADD CONSTRAINT broadcasts_channel_fkey FOREIGN KEY (account_id, channel_id)
        REFERENCES public.channels(account_id, id);
CREATE INDEX broadcasts_account_channel_idx ON public.broadcasts(account_id, channel_id);

COMMENT ON TABLE public.channels IS 'Workspace channel metadata; provider credentials live in provider-specific tables. No one-channel-per-workspace limit.';
COMMENT ON COLUMN public.channels.channel_type IS 'Extensible channel identifier: whatsapp initially; future provider types require their own implementation.';
COMMENT ON COLUMN public.channels.enabled IS 'Local enable/disable switch, not proof of provider registration or webhook health.';
COMMENT ON COLUMN public.whatsapp_config.channel_id IS 'One WhatsApp credential/config row per channel, many per workspace. Ciphertext format is unchanged.';
COMMENT ON COLUMN public.conversations.channel_id IS 'Mandatory receiving/sending channel. Messages inherit it through conversation_id.';
COMMENT ON COLUMN public.broadcasts.channel_id IS 'Explicit sender channel; never pick the first workspace config implicitly.';

ALTER TABLE public.channels ENABLE ROW LEVEL SECURITY;
CREATE POLICY channels_select ON public.channels FOR SELECT
    USING (public.is_account_member(account_id));
CREATE POLICY channels_insert ON public.channels FOR INSERT
    WITH CHECK (public.is_account_member(account_id, 'admin'::public.account_role_enum));
CREATE POLICY channels_update ON public.channels FOR UPDATE
    USING (public.is_account_member(account_id, 'admin'::public.account_role_enum))
    WITH CHECK (public.is_account_member(account_id, 'admin'::public.account_role_enum));
CREATE POLICY channels_delete ON public.channels FOR DELETE
    USING (public.is_account_member(account_id, 'admin'::public.account_role_enum));
GRANT SELECT, INSERT, UPDATE, DELETE ON public.channels TO wc_app, wc_worker;

-- Ordinary members need metadata, not stored provider credentials. Sending and
-- webhooks will use reviewed, explicitly scoped Java worker-side repositories.
DROP POLICY whatsapp_config_select ON public.whatsapp_config;
CREATE POLICY whatsapp_config_select ON public.whatsapp_config FOR SELECT
    USING (public.is_account_member(account_id, 'admin'::public.account_role_enum));

-- Retained SQL helpers must obey the new channel boundary too.
CREATE OR REPLACE FUNCTION public.merge_duplicate_conversations() RETURNS integer
    LANGUAGE plpgsql SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
DECLARE
  v_group    RECORD;
  v_survivor UUID;
  v_losers   UUID[];
  v_all      UUID[];
  v_merged   INTEGER := 0;
BEGIN
  FOR v_group IN
    SELECT account_id,
           channel_id,
           contact_id,
           array_agg(id ORDER BY created_at ASC, id ASC) AS ids,
           COALESCE(SUM(unread_count), 0)                AS total_unread
    FROM conversations
    GROUP BY account_id, channel_id, contact_id
    HAVING count(*) > 1
  LOOP
    v_all      := v_group.ids;
    v_survivor := v_all[1];
    v_losers   := v_all[2:array_length(v_all, 1)];

    -- Re-point every conversation-scoped child from the losers onto
    -- the survivor. None of these carry a conversation-scoped unique
    -- constraint (message_id is intentionally non-unique — see
    -- migration 009), so a plain UPDATE is safe. Doing this BEFORE the
    -- delete is what saves the ON DELETE CASCADE children (messages,
    -- message_reactions, notifications) from being removed with the
    -- loser conversations.
    UPDATE messages          SET conversation_id = v_survivor WHERE conversation_id = ANY(v_losers);
    UPDATE message_reactions SET conversation_id = v_survivor WHERE conversation_id = ANY(v_losers);
    UPDATE deals             SET conversation_id = v_survivor WHERE conversation_id = ANY(v_losers);
    UPDATE flow_runs         SET conversation_id = v_survivor WHERE conversation_id = ANY(v_losers);
    UPDATE notifications     SET conversation_id = v_survivor WHERE conversation_id = ANY(v_losers);
    UPDATE ai_usage_log      SET conversation_id = v_survivor WHERE conversation_id = ANY(v_losers);

    -- Roll the merged unread counts onto the survivor and re-derive
    -- its last-message summary from the now-complete message set, so
    -- the surviving thread reflects the full history.
    UPDATE conversations c
    SET unread_count      = v_group.total_unread,
        last_message_text = lm.content_text,
        last_message_at   = lm.created_at,
        updated_at        = NOW()
    FROM (
      SELECT content_text, created_at
      FROM messages
      WHERE conversation_id = v_survivor
      ORDER BY created_at DESC
      LIMIT 1
    ) lm
    WHERE c.id = v_survivor;

    -- Survivor may have no messages at all (edge case). Still fold in
    -- the merged unread count in that case.
    UPDATE conversations
    SET unread_count = v_group.total_unread,
        updated_at   = NOW()
    WHERE id = v_survivor
      AND NOT EXISTS (SELECT 1 FROM messages WHERE conversation_id = v_survivor);

    DELETE FROM conversations WHERE id = ANY(v_losers);

    v_merged := v_merged + COALESCE(array_length(v_losers, 1), 0);
  END LOOP;

  RETURN v_merged;
END;
$$;

CREATE OR REPLACE FUNCTION public.redeem_invitation(p_token_hash text) RETURNS uuid
    LANGUAGE plpgsql SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
DECLARE
  v_caller_id UUID := app.current_user_id();
  v_inv account_invitations%ROWTYPE;
  v_old_account_id UUID;
  v_old_account_owner UUID;
  v_has_data BOOLEAN;
BEGIN
  IF v_caller_id IS NULL THEN
    RAISE EXCEPTION 'Unauthorized' USING ERRCODE = '42501';
  END IF;

  SELECT * INTO v_inv
  FROM account_invitations
  WHERE token_hash = p_token_hash
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Invitation not found' USING ERRCODE = '22023';
  END IF;
  IF v_inv.accepted_at IS NOT NULL THEN
    RAISE EXCEPTION 'Invitation has already been redeemed'
      USING ERRCODE = '22023';
  END IF;
  IF v_inv.expires_at <= NOW() THEN
    RAISE EXCEPTION 'Invitation has expired' USING ERRCODE = '22023';
  END IF;

  -- Caller's current account + its owner.
  SELECT p.account_id, a.owner_user_id
  INTO v_old_account_id, v_old_account_owner
  FROM profiles p
  JOIN accounts a ON a.id = p.account_id
  WHERE p.user_id = v_caller_id FOR UPDATE OF p;

  IF v_old_account_id IS NULL THEN
    -- Defensive — every wc_app user has a profile post-017.
    RAISE EXCEPTION 'Caller has no profile' USING ERRCODE = '42501';
  END IF;

  -- Edge case: the inviter sent themselves a link, or the
  -- caller is somehow already in the inviter's account.
  IF v_old_account_id = v_inv.account_id THEN
    RAISE EXCEPTION 'You are already a member of this account'
      USING ERRCODE = '23505';
  END IF;

  PERFORM id FROM accounts WHERE id IN (v_old_account_id,v_inv.account_id) ORDER BY id FOR UPDATE;
  IF EXISTS (SELECT 1 FROM profiles WHERE account_id=v_old_account_id AND user_id<>v_caller_id) THEN
    RAISE EXCEPTION 'Your account has teammates; sign up with a different email to join this one' USING ERRCODE='23505';
  END IF;
  -- Safety: the caller must be the SOLE OWNER of their current
  -- account (i.e. their fresh personal account from signup or a
  -- prior removal). Any other state means they're either:
  --   - a member of another shared account (joining a second
  --     would silently orphan their access to the first), or
  --   - the owner of an account with teammates (they'd abandon
  --     their team to join the inviter's).
  -- Either way, the safe answer is "make a different login".
  IF v_old_account_owner <> v_caller_id THEN
    RAISE EXCEPTION 'You are already in a shared account; sign up with a different email to join this one'
      USING ERRCODE = '23505';
  END IF;

  -- Belt: even if they own their account, refuse if it has any
  -- domain data — joining would orphan their contacts, deals,
  -- broadcasts, automations, flows, templates, etc.
  SELECT EXISTS (
    SELECT 1 FROM channels WHERE account_id = v_old_account_id
    UNION ALL SELECT 1 FROM contacts WHERE account_id = v_old_account_id
    UNION ALL SELECT 1 FROM conversations WHERE account_id = v_old_account_id
    UNION ALL SELECT 1 FROM broadcasts WHERE account_id = v_old_account_id
    UNION ALL SELECT 1 FROM automations WHERE account_id = v_old_account_id
    UNION ALL SELECT 1 FROM flows WHERE account_id = v_old_account_id
    UNION ALL SELECT 1 FROM pipelines WHERE account_id = v_old_account_id
    UNION ALL SELECT 1 FROM message_templates WHERE account_id = v_old_account_id
    UNION ALL SELECT 1 FROM tags WHERE account_id = v_old_account_id
    UNION ALL SELECT 1 FROM custom_fields WHERE account_id = v_old_account_id
    UNION ALL SELECT 1 FROM contact_notes WHERE account_id = v_old_account_id
    UNION ALL SELECT 1 FROM whatsapp_config WHERE account_id = v_old_account_id
    UNION ALL SELECT 1 FROM stored_objects WHERE account_id=v_old_account_id
    UNION ALL SELECT 1 FROM ai_configs WHERE account_id=v_old_account_id
    UNION ALL SELECT 1 FROM ai_knowledge_documents WHERE account_id=v_old_account_id
    UNION ALL SELECT 1 FROM ai_usage_log WHERE account_id=v_old_account_id
    UNION ALL SELECT 1 FROM quick_replies WHERE account_id=v_old_account_id
    UNION ALL SELECT 1 FROM api_keys WHERE account_id=v_old_account_id
    UNION ALL SELECT 1 FROM webhook_endpoints WHERE account_id=v_old_account_id
    LIMIT 1
  ) INTO v_has_data;

  IF v_has_data THEN
    RAISE EXCEPTION 'Your account already contains data; sign up with a different email to join this one'
      USING ERRCODE = '23505';
  END IF;

  -- Move the profile first so the cascade-on-delete of the old
  -- account doesn't try to nuke this user's profile too.
  UPDATE profiles
  SET account_id = v_inv.account_id,
      account_role = v_inv.role
  WHERE user_id = v_caller_id;

  UPDATE account_invitations
  SET accepted_at = NOW(),
      accepted_by_user_id = v_caller_id
  WHERE id = v_inv.id;

  -- Clean up the orphan personal account. Empty by the checks
  -- above, so this is purely housekeeping — no cascades fire
  -- because no other rows reference it.
  DELETE FROM accounts WHERE id = v_old_account_id;

  RETURN v_inv.account_id;
END;
$$;

-- The old worker-only helper had no channel argument. Remove that ambiguous
-- signature; future Java callers must select the sender explicitly.
DROP FUNCTION public.create_broadcast_with_recipients(uuid, uuid, text, text, text, integer, uuid[], jsonb[]);
CREATE OR REPLACE FUNCTION public.create_broadcast_with_recipients(p_account_id uuid, p_user_id uuid, p_channel_id uuid, p_name text, p_template_name text, p_template_language text, p_total_recipients integer, p_contact_ids uuid[], p_template_params jsonb[]) RETURNS TABLE(broadcast_id uuid, recipient_id uuid, contact_id uuid)
    LANGUAGE plpgsql SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
DECLARE
  v_broadcast_id UUID;
BEGIN
  IF NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=p_user_id AND account_id=p_account_id) THEN
    RAISE EXCEPTION 'Broadcast user is not a workspace member' USING ERRCODE='42501';
  END IF;
  IF EXISTS (
    SELECT 1 FROM unnest(p_contact_ids) AS requested(id)
    LEFT JOIN contacts c ON c.id=requested.id AND c.account_id=p_account_id
    WHERE c.id IS NULL
  ) THEN
    RAISE EXCEPTION 'Broadcast recipient does not belong to workspace' USING ERRCODE='23503';
  END IF;
  INSERT INTO broadcasts (
    account_id, user_id, channel_id, name, template_name,
    template_language, status, total_recipients
  )
  VALUES (
    p_account_id, p_user_id, p_channel_id, p_name, p_template_name,
    p_template_language, 'sending', p_total_recipients
  )
  RETURNING id INTO v_broadcast_id;

  -- Two-array unnest pairs each contact with its params positionally.
  -- A shorter params array pads with NULL, which the resume path reads
  -- as "no params" — the same as a pre-038 row.
  RETURN QUERY
  WITH ins AS (
    INSERT INTO broadcast_recipients (
      broadcast_id, contact_id, status, template_params
    )
    SELECT v_broadcast_id, t.cid, 'pending', t.prm
    FROM unnest(p_contact_ids, p_template_params) AS t(cid, prm)
    -- Qualified: a bare `contact_id` collides with the RETURNS TABLE
    -- output variable of the same name. This is the whole fix.
    RETURNING id, broadcast_recipients.contact_id
  )
  SELECT v_broadcast_id, ins.id, ins.contact_id
  FROM ins;
END;
$$;
REVOKE ALL ON FUNCTION public.create_broadcast_with_recipients(uuid, uuid, uuid, text, text, text, integer, uuid[], jsonb[]) FROM PUBLIC, wc_app, wc_auth;
GRANT EXECUTE ON FUNCTION public.create_broadcast_with_recipients(uuid, uuid, uuid, text, text, text, integer, uuid[], jsonb[]) TO wc_worker;
