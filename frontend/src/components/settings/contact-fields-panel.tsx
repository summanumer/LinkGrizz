"use client";
import { useEffect, useState } from "react";
import { ContactRound, LockKeyhole, Plus, Search } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import {
  Dialog,
  DialogContent,
  DialogTitle,
  DialogDescription,
} from "@/components/ui/dialog";
import {
  builtinFields,
  loadFields,
  createField,
  type ContactField,
  type FieldType,
} from "@/lib/api/contact-fields";

export function ContactFieldsPanel() {
  const [fields, setFields] = useState<ContactField[]>([]),
    [canManage, setCanManage] = useState(false),
    [query, setQuery] = useState(""),
    [error, setError] = useState(""),
    [loading, setLoading] = useState(true),
    [open, setOpen] = useState(false),
    [busy, setBusy] = useState(false);
  const [name, setName] = useState(""),
    [key, setKey] = useState(""),
    [keyEdited, setKeyEdited] = useState(false),
    [description, setDescription] = useState(""),
    [type, setType] = useState<FieldType>("text"),
    [options, setOptions] = useState("");
  useEffect(() => {
    let cancelled = false;
    loadFields().then((result) => {
      if (cancelled) return;
      setError(result.error?.message ?? "");
      setFields(result.data?.fields ?? []);
      setCanManage(result.data?.canManage ?? false);
      setLoading(false);
    });
    return () => {
      cancelled = true;
    };
  }, []);
  const matches = (text: string) =>
    text.toLowerCase().includes(query.toLowerCase());
  async function submit(e: React.FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError("");
    const result = await createField({
      name,
      key,
      description,
      type,
      options:
        type === "dropdown"
          ? options
              .split("\n")
              .map((s) => s.trim())
              .filter(Boolean)
          : [],
    });
    if (result.error) setError(result.error.message);
    else {
      setFields([...fields, result.data!]);
      setOpen(false);
    }
    setBusy(false);
  }
  return (
    <section className="space-y-6">
      <div className="flex items-start gap-3">
        <ContactRound className="mt-1 size-6" />
        <div>
          <h2 className="text-xl font-semibold">Contact fields</h2>
          <p className="mt-2 text-sm text-muted-foreground">
            Extra details you keep about each contact, such as their city or
            order number. Use them in messages and bots.
          </p>
        </div>
      </div>
      {error && !open && (
        <p role="alert" className="text-sm text-destructive">
          {error}
        </p>
      )}
      <div className="flex flex-wrap justify-between gap-3">
        <div className="relative w-full max-w-sm">
          <Search className="absolute left-3 top-3 size-4 text-muted-foreground" />
          <Input
            className="pl-9"
            aria-label="Search contact fields"
            placeholder="Search contact fields"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
        </div>
        <Button
          className="bg-emerald-700 text-white hover:bg-emerald-800"
          disabled={!canManage || loading}
          onClick={() => {
            setName("");
            setKey("");
            setKeyEdited(false);
            setDescription("");
            setType("text");
            setOptions("");
            setError("");
            setOpen(true);
          }}
        >
          <Plus className="size-4" />
          Add custom field
        </Button>
      </div>
      <div className="overflow-x-auto rounded-xl border border-border">
        <table className="w-full min-w-[700px] text-left text-sm">
          <thead className="border-b border-border text-muted-foreground">
            <tr>
              {[
                "Name",
                "Field ID",
                "Description",
                "Type",
                "Date added",
                "Actions",
              ].map((label) => (
                <th key={label} className="px-4 py-4 font-medium">
                  {label}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {builtinFields
              .filter((f) => matches(`${f.name} ${f.key}`))
              .map((f) => (
                <tr
                  key={f.key}
                  className="border-b border-border last:border-0"
                >
                  <td className="px-4 py-5 font-medium">{f.name}</td>
                  <td className="px-4 py-5 font-mono text-xs">{f.key}</td>
                  <td className="max-w-72 px-4 py-5 text-muted-foreground">
                    {f.description}
                  </td>
                  <td className="px-4 py-5">
                    {f.key === "email"
                      ? "Email"
                      : f.key === "phone"
                        ? "Phone number"
                        : f.key === "country"
                          ? "Country"
                          : "Text"}
                  </td>
                  <td className="px-4 py-5 text-muted-foreground">Built-in</td>
                  <td className="px-4 py-5">
                    <LockKeyhole
                      className="size-4 text-muted-foreground"
                      aria-label="Built-in field"
                    />
                  </td>
                </tr>
              ))}
            {fields
              .filter((f) => matches(`${f.name} ${f.key}`))
              .map((f) => (
                <tr key={f.id} className="border-b border-border last:border-0">
                  <td className="px-4 py-5 font-medium">{f.name}</td>
                  <td className="px-4 py-5 font-mono text-xs">{f.key}</td>
                  <td className="max-w-72 px-4 py-5 text-muted-foreground">
                    {f.description || "—"}
                  </td>
                  <td className="px-4 py-5 capitalize">{f.type}</td>
                  <td className="whitespace-nowrap px-4 py-5">
                    {new Date(f.createdAt).toLocaleDateString()}
                  </td>
                  <td className="px-4 py-5 text-xs text-muted-foreground">
                    Custom
                  </td>
                </tr>
              ))}
          </tbody>
        </table>
      </div>
      {loading && <p role="status">Loading contact fields…</p>}
      <Dialog
        open={open}
        onOpenChange={(value) => {
          if (!busy) setOpen(value);
        }}
      >
        <DialogContent className="max-h-[90dvh] overflow-y-auto sm:max-w-xl">
          <DialogTitle>Add custom field</DialogTitle>
          <DialogDescription>
            Create a reusable field. Each contact keeps their own value.
          </DialogDescription>
          <form onSubmit={submit} className="space-y-4">
            {error && (
              <p role="alert" className="text-sm text-destructive">
                {error}
              </p>
            )}
            <label className="block space-y-2 text-sm">
              Name
              <Input
                aria-label="Field name"
                placeholder="Plan"
                value={name}
                required
                maxLength={100}
                disabled={busy}
                onChange={(e) => {
                  setName(e.target.value);
                  if (!keyEdited)
                    setKey(
                      e.target.value
                        .toLowerCase()
                        .replace(/[^a-z0-9]+/g, "_")
                        .replace(/^_+|_+$/g, "")
                        .slice(0, 64),
                    );
                }}
              />
            </label>
            <label className="block space-y-2 text-sm">
              Field ID
              <Input
                aria-label="Field ID"
                placeholder="plan"
                value={key}
                required
                pattern="[a-z][a-z0-9_]{0,63}"
                disabled={busy}
                onChange={(e) => {
                  setKey(e.target.value);
                  setKeyEdited(true);
                }}
              />
              <span className="text-xs text-muted-foreground">
                What the API and a bot call this field. It can’t be changed
                later.
              </span>
            </label>
            <label className="block space-y-2 text-sm">
              Description{" "}
              <span className="text-muted-foreground">Optional</span>
              <Textarea
                aria-label="Field description"
                value={description}
                maxLength={1000}
                disabled={busy}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="The plan they signed up for"
              />
            </label>
            <label className="block space-y-2 text-sm">
              Type
              <select
                aria-label="Field type"
                value={type}
                disabled={busy}
                className="h-11 w-full rounded-md border border-input bg-background px-3"
                onChange={(e) => setType(e.target.value as FieldType)}
              >
                {["text", "number", "date", "dropdown"].map((t) => (
                  <option key={t} value={t}>
                    {t[0].toUpperCase() + t.slice(1)}
                  </option>
                ))}
              </select>
            </label>
            {type === "dropdown" && (
              <label className="block space-y-2 text-sm">
                Options
                <Textarea
                  aria-label="Dropdown options"
                  value={options}
                  required
                  disabled={busy}
                  onChange={(e) => setOptions(e.target.value)}
                  placeholder={"Basic\nPro"}
                />
                <span className="text-xs text-muted-foreground">
                  One unique option per line.
                </span>
              </label>
            )}
            <div className="flex justify-end gap-2">
              <Button
                type="button"
                variant="outline"
                disabled={busy}
                onClick={() => setOpen(false)}
              >
                Cancel
              </Button>
              <Button
                type="submit"
                className="bg-emerald-700 text-white hover:bg-emerald-800"
                disabled={busy}
              >
                {busy ? "Creating…" : "Create field"}
              </Button>
            </div>
          </form>
        </DialogContent>
      </Dialog>
    </section>
  );
}
