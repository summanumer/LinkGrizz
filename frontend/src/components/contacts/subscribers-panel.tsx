"use client";
import { useEffect, useState } from "react";
import { Plus, UsersRound } from "lucide-react";
import { useAuth } from "@/hooks/use-auth";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import {
  Dialog,
  DialogContent,
  DialogTitle,
  DialogDescription,
} from "@/components/ui/dialog";
import {
  loadContacts,
  loadFields,
  saveContact,
  type ContactField,
  type ContactRecord,
} from "@/lib/api/contact-fields";
const empty = () => ({
  phone: "",
  firstName: "",
  lastName: "",
  email: "",
  country: "",
  values: {} as Record<string, string>,
});
export function SubscribersPanel() {
  const { accountRole } = useAuth();
  const [contacts, setContacts] = useState<ContactRecord[]>([]),
    [fields, setFields] = useState<ContactField[]>([]),
    [query, setQuery] = useState(""),
    [error, setError] = useState(""),
    [loading, setLoading] = useState(true),
    [open, setOpen] = useState(false),
    [busy, setBusy] = useState(false),
    [id, setId] = useState<string>();
  const [draft, setDraft] = useState(empty);
  useEffect(() => {
    let cancelled = false;
    Promise.all([loadContacts(), loadFields()]).then(([list, definitions]) => {
      if (cancelled) return;
      setError(list.error?.message ?? definitions.error?.message ?? "");
      setContacts(list.data?.contacts ?? []);
      setFields(definitions.data?.fields ?? []);
      setLoading(false);
    });
    return () => {
      cancelled = true;
    };
  }, []);
  const canEdit = !!accountRole && accountRole !== "viewer";
  function edit(contact?: ContactRecord) {
    setId(contact?.id);
    setDraft(
      contact
        ? {
            phone: contact.phone,
            firstName: contact.firstName,
            lastName: contact.lastName,
            email: contact.email,
            country: contact.country,
            values: { ...contact.values },
          }
        : empty(),
    );
    setError("");
    setOpen(true);
  }
  async function submit(e: React.FormEvent) {
    e.preventDefault();
    setBusy(true);
    const result = await saveContact(draft, id);
    if (result.error) setError(result.error.message);
    else {
      const updated = result.data!;
      setContacts((current) => [
        updated,
        ...current.filter((c) => c.id !== updated.id),
      ]);
      setOpen(false);
    }
    setBusy(false);
  }
  return (
    <section className="space-y-6 p-5 sm:p-8">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-semibold">
            <UsersRound className="size-6" />
            Subscribers
          </h1>
          <p className="mt-2 text-sm text-muted-foreground">
            Contact details and values used by your automation bots.
          </p>
        </div>
        <Button disabled={!canEdit} onClick={() => edit()}>
          <Plus className="size-4" />
          Add contact
        </Button>
      </div>
      {error && !open && (
        <p role="alert" className="text-destructive">
          {error}
        </p>
      )}
      <Input
        aria-label="Search contacts"
        placeholder="Search loaded contacts"
        value={query}
        onChange={(e) => setQuery(e.target.value)}
        className="max-w-sm"
      />
      <p className="text-xs text-muted-foreground">
        Showing up to 100 recent contacts. Incoming WhatsApp messages create
        contacts automatically.
      </p>
      <div className="overflow-x-auto rounded-xl border border-border">
        <table className="w-full min-w-[550px] text-left text-sm">
          <thead className="border-b border-border text-muted-foreground">
            <tr>
              {["Name", "Phone number", "Email", "Country", ""].map(
                (name, index) => (
                  <th key={index} className="p-4 font-medium">
                    {name}
                  </th>
                ),
              )}
            </tr>
          </thead>
          <tbody>
            {contacts
              .filter((c) =>
                `${c.fullName} ${c.phone} ${c.email}`
                  .toLowerCase()
                  .includes(query.toLowerCase()),
              )
              .map((c) => (
                <tr key={c.id} className="border-b border-border last:border-0">
                  <td className="p-4 font-medium">
                    {c.fullName || "Unnamed contact"}
                  </td>
                  <td className="p-4">+{c.phone}</td>
                  <td className="p-4">{c.email || "—"}</td>
                  <td className="p-4">{c.country || "—"}</td>
                  <td className="p-4">
                    <Button variant="outline" size="sm" onClick={() => edit(c)}>
                      {canEdit ? "Edit contact" : "View contact"}
                    </Button>
                  </td>
                </tr>
              ))}
          </tbody>
        </table>
        {!loading && contacts.length === 0 && (
          <p className="p-6 text-sm text-muted-foreground">No contacts yet.</p>
        )}
      </div>
      {loading && <p role="status">Loading contacts…</p>}
      <Dialog
        open={open}
        onOpenChange={(value) => {
          if (!busy) setOpen(value);
        }}
      >
        <DialogContent className="max-h-[90dvh] overflow-y-auto sm:max-w-xl">
          <DialogTitle>{id ? "Contact details" : "Add contact"}</DialogTitle>
          <DialogDescription>
            Custom values are stored only for this contact.
          </DialogDescription>
          <form className="space-y-4" onSubmit={submit}>
            {error && (
              <p role="alert" className="text-destructive">
                {error}
              </p>
            )}
            <fieldset disabled={busy || !canEdit} className="space-y-4">
              <div className="grid gap-4 sm:grid-cols-2">
                {(
                  [
                    ["firstName", "First name"],
                    ["lastName", "Last name"],
                    ["phone", "Phone number"],
                    ["email", "Email"],
                    ["country", "Country"],
                  ] as const
                ).map(([key, label]) => (
                  <label key={key} className="block space-y-2 text-sm">
                    {label}
                    <Input
                      aria-label={label}
                      type={key === "email" ? "email" : "text"}
                      value={draft[key]}
                      required={key === "phone"}
                      maxLength={
                        key === "email" ? 254 : key === "phone" ? 40 : 100
                      }
                      onChange={(e) =>
                        setDraft({ ...draft, [key]: e.target.value })
                      }
                    />
                  </label>
                ))}
              </div>
              {fields.length > 0 && (
                <h3 className="border-t border-border pt-4 text-sm font-semibold">
                  Custom fields
                </h3>
              )}
              {fields.map((field) => (
                <label key={field.id} className="block space-y-2 text-sm">
                  {field.name}
                  {field.type === "dropdown" ? (
                    <select
                      aria-label={field.name}
                      className="h-10 w-full rounded-md border border-input bg-background px-3"
                      value={draft.values[field.key] ?? ""}
                      onChange={(e) =>
                        setDraft({
                          ...draft,
                          values: {
                            ...draft.values,
                            [field.key]: e.target.value,
                          },
                        })
                      }
                    >
                      <option value="">Not set</option>
                      {field.options.map((option) => (
                        <option key={option}>{option}</option>
                      ))}
                    </select>
                  ) : (
                    <Input
                      aria-label={field.name}
                      type={
                        field.type === "date"
                          ? "date"
                          : field.type === "number"
                            ? "number"
                            : "text"
                      }
                      step={field.type === "number" ? "any" : undefined}
                      value={draft.values[field.key] ?? ""}
                      maxLength={4096}
                      onChange={(e) =>
                        setDraft({
                          ...draft,
                          values: {
                            ...draft.values,
                            [field.key]: e.target.value,
                          },
                        })
                      }
                    />
                  )}
                  <span className="text-xs text-muted-foreground">
                    {field.description}
                  </span>
                </label>
              ))}
              {canEdit && (
                <Button type="submit" disabled={busy}>
                  {busy ? "Saving…" : "Save contact"}
                </Button>
              )}
            </fieldset>
          </form>
        </DialogContent>
      </Dialog>
    </section>
  );
}
