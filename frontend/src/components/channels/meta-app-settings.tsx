"use client";

import { useState, type FormEvent } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { channelMutation, type MetaAppConfig } from "@/lib/api/channels";

export function MetaAppSettings({ value, onSaved }: { value: MetaAppConfig; onSaved: () => Promise<void> }) {
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); const element = event.currentTarget; const form = new FormData(element);
    setBusy(true); setError(null); setMessage(null);
    const secret = String(form.get("appSecret") ?? "").trim();
    const response = await channelMutation<MetaAppConfig>("/api/workspace/meta-app", "PUT", {
      appId: String(form.get("appId") ?? "").trim(), publicBaseUrl: String(form.get("publicBaseUrl") ?? "").trim(),
      expectedRevision: value.revision, ...(secret ? { appSecret: secret } : {}),
    });
    if (response.error) { setError(response.error.message); if (response.error.status === 409) await onSaved(); }
    else { element.reset(); await onSaved(); setMessage("Meta app settings saved. Test the app, then connect your number."); }
    setBusy(false);
  }
  async function test() {
    setBusy(true); setError(null); setMessage(null);
    const response = await channelMutation("/api/workspace/meta-app/test", "POST", {});
    if (response.error) setError(response.error.message); else setMessage("Meta app credentials checked successfully. This does not check channel permissions or webhook delivery.");
    setBusy(false);
  }
  return <section className="rounded-2xl border border-border bg-card p-5 sm:p-6" aria-labelledby="meta-app-title">
    <h3 id="meta-app-title" className="font-semibold">Meta app settings</h3><p className="mt-1 max-w-2xl text-sm text-muted-foreground">Use your Meta developer app for this workspace. These settings are shared by its WhatsApp channels. The App Secret is encrypted and never shown again.</p>
    {!value.encryptionReady && <p role="alert" className="mt-3 text-sm text-destructive">The server encryption key must be configured before credentials can be saved.</p>}
    <form key={value.revision} onSubmit={save} className="mt-5 grid gap-4 sm:grid-cols-2">
      <div className="space-y-2"><Label htmlFor="meta-app-id">App ID</Label><Input id="meta-app-id" name="appId" defaultValue={value.appId ?? ""} required pattern="[0-9]{1,40}" maxLength={40} inputMode="numeric" disabled={busy} /></div>
      <div className="space-y-2"><Label htmlFor="meta-app-secret">{value.configured ? "New App Secret (optional)" : "App Secret"}</Label><Input id="meta-app-secret" name="appSecret" type="password" autoComplete="off" required={!value.configured} maxLength={4096} placeholder={value.configured ? "Leave blank to keep the saved secret" : "From Meta App Settings → Basic"} disabled={busy} /></div>
      <div className="space-y-2 sm:col-span-2"><Label htmlFor="meta-public-base">Public HTTPS URL (for webhooks)</Label><Input id="meta-public-base" name="publicBaseUrl" type="url" defaultValue={value.publicBaseUrl ?? ""} placeholder="https://your-tunnel.ngrok-free.app" maxLength={300} disabled={busy} /><p className="text-xs text-muted-foreground">Enter the public base URL only. For local testing, point your HTTPS tunnel at port 3001 or 8081. We generate the full callback path.</p></div>
      <div className="flex flex-wrap gap-2 sm:col-span-2"><Button type="submit" disabled={busy || !value.encryptionReady}>{busy ? "Working…" : "Save Meta app"}</Button><Button type="button" variant="outline" disabled={busy || !value.configured} onClick={() => void test()}>Test app configuration</Button></div>
    </form>
    {error && <p role="alert" className="mt-3 text-sm text-destructive">{error}</p>}
    {message && <p role="status" className="mt-3 text-sm text-primary">{message}</p>}
  </section>;
}
