"use client";

import { useState, type FormEvent } from "react";
import { MessageCircle, LockKeyhole } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Dialog, DialogContent, DialogHeader, DialogTitle, DialogDescription, DialogFooter } from "@/components/ui/dialog";
import { CHANNELS_API, channelMutation, type Channel } from "@/lib/api/channels";

export function ChannelForm({ channel, onClose, onSaved }: {
  channel?: Channel; onClose: () => void; onSaved: () => Promise<void>;
}) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setBusy(true); setError(null);
    const token = String(form.get("accessToken") ?? "").trim();
    const name = String(form.get("name") ?? "").trim();
    const body = channel
      ? { name, expectedRevision: channel.revision, ...(token ? { accessToken: token } : {}) }
      : { name, phoneNumberId: String(form.get("phoneNumberId") ?? "").trim(), wabaId: String(form.get("wabaId") ?? "").trim(), accessToken: token };
    const result = await channelMutation(channel ? `${CHANNELS_API}/${channel.id}` : `${CHANNELS_API}/whatsapp/manual`, channel ? "PATCH" : "POST", body);
    if (result.error) { setBusy(false); if (result.error.status === 409) await onSaved(); setError(result.error.message); return; }
    await onSaved(); onClose();
  }
  return <Dialog open onOpenChange={(open) => { if (!open && !busy) onClose(); }}>
    <DialogContent className="max-h-[90dvh] overflow-y-auto sm:max-w-lg">
      <DialogHeader>
        <div className="mb-3 flex size-11 items-center justify-center rounded-xl bg-emerald-500/10 text-emerald-600"><MessageCircle className="size-6" /></div>
        <DialogTitle>{channel ? "Manage WhatsApp channel" : "Add WhatsApp channel"}</DialogTitle>
        <DialogDescription>{channel ? "Rename this channel or securely replace its access token. The connected number stays the same." : "Connect your WhatsApp Business number using credentials from your Meta developer app."}</DialogDescription>
      </DialogHeader>
      {!channel && <div className="grid grid-cols-2 gap-2 text-sm">
        <div className="rounded-lg border border-primary bg-primary/5 px-3 py-3 font-medium text-primary">Manual API connection</div>
        <button type="button" disabled className="rounded-lg border border-border px-3 py-3 text-left text-muted-foreground opacity-60">Connect with Meta<br /><span className="text-xs">Coming later</span></button>
      </div>}
      <form onSubmit={submit} className="space-y-4">
        <div className="space-y-2"><Label htmlFor="channel-name">Channel name</Label><Input id="channel-name" name="name" required maxLength={100} defaultValue={channel?.name} placeholder="Customer support" disabled={busy} /></div>
        {!channel && <>
          <div className="space-y-2"><Label htmlFor="channel-phone">Phone number ID</Label><Input id="channel-phone" name="phoneNumberId" required pattern="[0-9]{1,40}" maxLength={40} inputMode="numeric" placeholder="Meta phone number ID" disabled={busy} /><p className="text-xs text-muted-foreground">Use the Meta ID, rather than the visible telephone number.</p></div>
          <div className="space-y-2"><Label htmlFor="channel-waba">WhatsApp business account ID (WABA)</Label><Input id="channel-waba" name="wabaId" required pattern="[0-9]{1,40}" maxLength={40} inputMode="numeric" placeholder="Meta WABA ID" disabled={busy} /></div>
        </>}
        <div className="space-y-2"><Label htmlFor="channel-token">{channel ? "New access token (optional)" : "Access token"}</Label><Input id="channel-token" name="accessToken" type="password" autoComplete="off" required={!channel} maxLength={8192} disabled={busy} placeholder={channel ? "Leave empty to keep the saved token" : "Paste the Meta access token"} /><p className="flex gap-1.5 text-xs text-muted-foreground"><LockKeyhole className="size-3.5 shrink-0" />Saved tokens are encrypted and never displayed again.</p></div>
        {!channel && <p className="rounded-lg bg-muted p-3 text-xs leading-relaxed text-muted-foreground">This checks credentials and number ownership. Configure the generated webhook callback after connecting. Inbox processing and replies are a later milestone. Test numbers do not need a registration PIN here.</p>}
        {error && <p role="alert" className="rounded-lg bg-destructive/10 p-3 text-sm text-destructive">{error}</p>}
        <DialogFooter><Button type="button" variant="outline" disabled={busy} onClick={onClose}>Cancel</Button><Button type="submit" disabled={busy}>{busy ? "Checking Meta…" : channel ? "Save changes" : "Connect channel"}</Button></DialogFooter>
      </form>
    </DialogContent>
  </Dialog>;
}
