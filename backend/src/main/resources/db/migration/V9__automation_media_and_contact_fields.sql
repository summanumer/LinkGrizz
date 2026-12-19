-- Additive media and contact-variable foundation. Existing bot reply snapshots stay valid.
ALTER TABLE public.contacts ADD COLUMN first_name text, ADD COLUMN last_name text, ADD COLUMN country text;
ALTER TABLE public.custom_fields ADD COLUMN field_key text, ADD COLUMN description text;
UPDATE public.custom_fields SET field_key='field_'||replace(id::text,'-','') WHERE field_key IS NULL;
ALTER TABLE public.custom_fields ALTER COLUMN field_key SET NOT NULL;
ALTER TABLE public.custom_fields ADD CONSTRAINT custom_fields_key_format CHECK(field_key ~ '^[a-z][a-z0-9_]{0,63}$');
ALTER TABLE public.custom_fields ADD CONSTRAINT custom_fields_account_key UNIQUE(account_id,field_key);
ALTER TABLE public.custom_fields ADD CONSTRAINT custom_fields_account_id_id_key UNIQUE(account_id,id);
CREATE FUNCTION public.keep_custom_field_identity() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF NEW.field_key IS DISTINCT FROM OLD.field_key OR NEW.field_type IS DISTINCT FROM OLD.field_type THEN
  RAISE EXCEPTION 'Contact field ID and type are immutable';
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER custom_field_identity BEFORE UPDATE ON public.custom_fields FOR EACH ROW EXECUTE FUNCTION public.keep_custom_field_identity();
ALTER TABLE public.contact_custom_values ADD COLUMN account_id uuid;
UPDATE public.contact_custom_values v SET account_id=c.account_id FROM public.contacts c WHERE c.id=v.contact_id;
ALTER TABLE public.contact_custom_values ALTER COLUMN account_id SET NOT NULL;
ALTER TABLE public.contact_custom_values ADD CONSTRAINT contact_values_contact_tenant_fk FOREIGN KEY(account_id,contact_id) REFERENCES public.contacts(account_id,id) ON DELETE CASCADE;
ALTER TABLE public.contact_custom_values ADD CONSTRAINT contact_values_field_tenant_fk FOREIGN KEY(account_id,custom_field_id) REFERENCES public.custom_fields(account_id,id) ON DELETE CASCADE;
CREATE TABLE public.automation_media (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
 account_id uuid NOT NULL REFERENCES public.accounts(id) ON DELETE CASCADE,
 user_id uuid NOT NULL REFERENCES identity.users(id),
 filename text NOT NULL CHECK(length(filename) BETWEEN 1 AND 255),
 media_type text NOT NULL CHECK(media_type IN ('image','video','audio','document')),
 mime_type text NOT NULL,
 byte_size bigint NOT NULL CHECK(byte_size>0 AND byte_size<=104857600),
 created_at timestamptz NOT NULL DEFAULT now(),
 UNIQUE(account_id,id)
);
CREATE INDEX automation_media_gallery_idx ON public.automation_media(account_id,created_at DESC,id);
ALTER TABLE public.automation_media ENABLE ROW LEVEL SECURITY;
CREATE POLICY automation_media_read ON public.automation_media FOR SELECT USING(public.is_account_member(account_id));
CREATE POLICY automation_media_insert ON public.automation_media FOR INSERT WITH CHECK(public.is_account_member(account_id,'agent'::public.account_role_enum));
GRANT SELECT,INSERT ON public.automation_media TO wc_app;
GRANT SELECT ON public.automation_media TO wc_worker;
COMMENT ON TABLE public.automation_media IS 'Private immutable workspace assets. Bytes are stored outside the database; upload to the destination Meta number at send time.';
COMMENT ON COLUMN public.contact_custom_values.account_id IS 'Composite foreign keys prevent a contact from referring to a field in another workspace.';
