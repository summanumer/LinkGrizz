"use client";

import { useState } from "react";
import { Copy, RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import type { MetaAppConfig } from "@/lib/api/channels";

export function WebhookSetup({ value, onRefresh }: { value: MetaAppConfig | null; onRefresh: () => Promise<void> }) {
  const [notice, setNotice] = useState<string | null>(null);
  async function copy(text: string) { try { await navigator.clipboard.writeText(text); setNotice("Copied."); } catch { setNotice("Copy is unavailable. Select and copy the field manually."); } }
  return <section aria-labelledby="webhook-title" className="space-y-3">
    <div className="flex flex-wrap items-center justify-between gap-3"><h3 id="webhook-title" className="text-lg font-semibold">Webhook setup</h3><Button variant="outline" size="sm" onClick={() => void onRefresh()}><RefreshCw />Refresh status</Button></div>
    <div className="space-y-4 rounded-2xl border border-border bg-card p-5 sm:p-6">
      {!value?.configured ? <p className="text-sm text-muted-foreground">Save the workspace Meta app settings to generate its webhook verification token and callback.</p> : <>
        <p className="text-sm text-muted-foreground">In your Meta app, open WhatsApp → Configuration → Webhooks. Enter these values, choose Verify and save, then subscribe to the messages field.</p>
        <div className="space-y-2"><Label htmlFor="webhook-callback">Callback URL</Label><div className="flex gap-2"><Input id="webhook-callback" readOnly value={value.callbackUrl ?? "Add a public HTTPS URL in Meta app settings first"} className="font-mono text-xs" /><Button size="icon" variant="outline" aria-label="Copy callback URL" disabled={!value.callbackUrl} onClick={() => void copy(value.callbackUrl!)}><Copy /></Button></div></div>
        <div className="space-y-2"><Label htmlFor="webhook-verify-token">Webhook verify token</Label><div className="flex gap-2"><Input id="webhook-verify-token" readOnly type="password" value={value.verifyToken ?? ""} autoComplete="off" className="font-mono text-xs" /><Button size="icon" variant="outline" aria-label="Copy verify token" disabled={!value.verifyToken} onClick={() => void copy(value.verifyToken!)}><Copy /></Button></div><p className="text-xs text-muted-foreground">This generated token verifies the callback challenge. It is different from your Meta access token and App Secret.</p></div>
        <dl className="grid gap-3 text-sm sm:grid-cols-2"><div><dt className="text-muted-foreground">Callback verification</dt><dd className="mt-1 font-medium">{value.verifiedAt ? `Verified ${new Date(value.verifiedAt).toLocaleString()}` : "Not verified yet"}</dd></div><div><dt className="text-muted-foreground">Last signed workspace receipt</dt><dd className="mt-1 font-medium">{value.lastEventAt ? new Date(value.lastEventAt).toLocaleString() : "No event received yet"}</dd></div></dl>
        <p className="rounded-lg bg-muted/60 p-3 text-xs leading-relaxed text-muted-foreground">Verified events are stored durably. Inbox processing and replies are the next milestone. Receipt status is shared across workspace channels for this app.</p>
      </>}
      {notice && <p role="status" className="text-xs text-primary">{notice}</p>}
    </div>
  </section>;
}
