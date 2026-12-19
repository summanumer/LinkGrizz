"use client";

import { useState } from "react";
import { ArrowLeft, ExternalLink, MessageCircle, Copy } from "lucide-react";
import { Button } from "@/components/ui/button";
import type { Channel, MetaAppConfig } from "@/lib/api/channels";
import { WebhookSetup } from "./webhook-setup";

export type ChannelAction = "test" | "subscribe" | "register" | "disconnect" | "reconnect";
export function ChannelManage({ channel, meta, canManage, busy, onBack, onEdit, onAction, onRefresh, onConfirm }: {
  channel: Channel; meta: MetaAppConfig | null; canManage: boolean; busy: boolean;
  onBack: () => void; onEdit: () => void; onAction: (action: ChannelAction) => void;
  onRefresh: () => Promise<void>; onConfirm: (kind: "disconnect" | "register") => void;
}) {
  const [copied, setCopied] = useState<string | null>(null);
  const number = (channel.displayAddress ?? "").replace(/\D/g, "");
  const chatLink = number ? `https://wa.me/${number}` : null;
  async function copy() { try { await navigator.clipboard.writeText(chatLink!); setCopied("Chat link copied."); } catch { setCopied("Select the chat link and copy it manually."); } }
  return <div className="space-y-7">
    <div className="flex flex-col items-start gap-4 border-b border-border pb-6 sm:flex-row sm:flex-wrap"><Button variant="ghost" onClick={onBack}><ArrowLeft />All channels</Button><div className="w-full min-w-0 sm:w-auto sm:flex-1"><h2 className="break-words text-xl font-semibold">Configure {channel.name}</h2><p className="mt-1 text-sm text-muted-foreground">Its chat link, connection details and webhook configuration.</p></div><span className="flex items-center gap-2 rounded-full bg-muted px-3 py-1.5 text-xs"><span className={`size-2 rounded-full ${channel.enabled && channel.connectionStatus === "valid" ? "bg-emerald-500" : "bg-amber-500"}`} />{!channel.enabled ? "Disabled" : channel.connectionStatus === "valid" ? "Credentials valid" : "Needs a check"}</span></div>
    <div className="flex flex-wrap items-center gap-4 rounded-2xl border border-border bg-card p-5"><div className="flex size-12 items-center justify-center rounded-2xl bg-emerald-500/10 text-emerald-600"><MessageCircle className="size-6" /></div><div className="min-w-0 flex-1"><p className="font-medium">WhatsApp Business</p><p className="mt-1 text-sm text-muted-foreground">{channel.lastError ?? "Check credentials, then configure the app callback to receive signed test events."}</p></div>{canManage && <div className="flex flex-wrap gap-2"><Button variant="outline" disabled={busy} onClick={() => onAction("test")}>Test connection</Button>{!channel.enabled && <Button disabled={busy} onClick={() => onAction("reconnect")}>Reconnect</Button>}<Button variant="outline" disabled={busy} onClick={onEdit}>Edit connection</Button></div>}</div>
    <section className="space-y-3"><h3 className="text-lg font-semibold">Chat link</h3><div className="rounded-2xl border border-border bg-card p-5 sm:p-6">{chatLink ? <><p className="text-sm text-muted-foreground">Anyone who opens this link can start a WhatsApp chat with this number.</p><p className="my-4 break-all rounded-lg border border-border bg-muted/30 p-3 font-mono text-sm">{chatLink}</p><div className="flex gap-2"><Button variant="outline" size="sm" onClick={() => void copy()}><Copy />Copy link</Button><a className="inline-flex items-center gap-2 rounded-lg border border-border px-3 text-sm" href={chatLink} target="_blank" rel="noopener noreferrer"><ExternalLink className="size-4" />Open</a></div>{copied && <p role="status" className="mt-3 text-xs text-primary">{copied}</p>}</> : <p className="text-sm text-muted-foreground">Verify the number to generate its chat link.</p>}</div></section>
    <section className="space-y-3"><h3 className="text-lg font-semibold">Details</h3><dl className="divide-y divide-border rounded-2xl border border-border bg-card px-5">{[
      ["Display name (Meta)", channel.providerDisplayName || "Not reported by Meta"], ["Phone number", channel.displayAddress ?? "Not checked"], ["Our channel API ID", channel.id],
      ["Meta Phone Number ID", channel.phoneNumberId ?? "Available to administrators"], ["WhatsApp Business account ID", channel.wabaId ?? "Available to administrators"],
    ].map(([label, value]) => <div key={label} className="grid gap-1 py-4 text-sm sm:grid-cols-[210px_minmax(0,1fr)]"><dt className="text-muted-foreground">{label}</dt><dd className="break-all font-medium">{value}</dd></div>)}</dl></section>
    {canManage && <>
      <section className="space-y-3"><h3 className="text-lg font-semibold">Registration &amp; subscription</h3><div className="space-y-4 rounded-2xl border border-border bg-card p-5"><p className="text-sm text-muted-foreground">Developer test numbers are normally already registered. Do not enter an SMS verification code as a registration PIN.</p><dl className="grid gap-4 text-sm sm:grid-cols-2"><div><dt className="text-muted-foreground">Registration</dt><dd className="mt-1">{channel.registeredAt ? "Confirmed by this application" : "Not confirmed by this application"}</dd></div><div><dt className="text-muted-foreground">Meta app subscription</dt><dd className="mt-1">{channel.subscribedAt ? "Confirmed" : "Not confirmed"}</dd></div></dl><div className="flex flex-wrap gap-2"><Button variant="outline" disabled={busy} onClick={() => onAction("subscribe")}>Subscribe app</Button><Button variant="outline" disabled={busy} onClick={() => onConfirm("register")}>Register number</Button></div></div></section>
      <WebhookSetup value={meta} onRefresh={onRefresh} />
      <section className="space-y-3"><h3 className="text-lg font-semibold text-destructive">Danger zone</h3><div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-destructive/25 bg-card p-5"><div><h4 className="font-medium">Disconnect this channel</h4><p className="mt-1 text-sm text-muted-foreground">Disable it in this workspace. Conversations, messages and Meta registration are preserved.</p></div><Button variant="destructive" disabled={busy || !channel.enabled} onClick={() => onConfirm("disconnect")}>Disconnect</Button></div></section>
    </>}
  </div>;
}
