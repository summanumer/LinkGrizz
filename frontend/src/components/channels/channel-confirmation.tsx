"use client";
import type { FormEvent } from "react";
import type { Channel } from "@/lib/api/channels";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Dialog, DialogContent, DialogHeader, DialogTitle, DialogDescription, DialogFooter } from "@/components/ui/dialog";
export function ChannelConfirmation({ channel, kind, busy, error, onClose, onConfirm }: { channel: Channel; kind: "disconnect" | "register"; busy: boolean; error: string | null; onClose: () => void; onConfirm: (pin?: string) => Promise<void> }) {
  function submit(event: FormEvent<HTMLFormElement>) { event.preventDefault(); const data = new FormData(event.currentTarget); void onConfirm(kind === "register" ? String(data.get("pin") ?? "") : undefined); }
  return <Dialog open onOpenChange={(open) => { if (!open && !busy) onClose(); }}><DialogContent><DialogHeader><DialogTitle>{kind === "disconnect" ? "Disconnect channel?" : "Register WhatsApp number"}</DialogTitle><DialogDescription>{kind === "disconnect" ? `Disable ${channel.name} in this workspace. Its history and Meta subscription will be preserved.` : "Only register a production number when Meta requires it. The six-digit two-step verification PIN is sent to Meta and is not saved. Test numbers normally do not need this step."}</DialogDescription></DialogHeader><form onSubmit={submit} className="space-y-4">{kind === "register" && <div className="space-y-2"><Label htmlFor="registration-pin">Two-step verification PIN</Label><Input id="registration-pin" name="pin" type="password" inputMode="numeric" pattern="[0-9]{6}" maxLength={6} required autoComplete="off" disabled={busy} /></div>}{error && <p role="alert" className="text-sm text-destructive">{error}</p>}<DialogFooter><Button type="button" variant="outline" disabled={busy} onClick={onClose}>Cancel</Button><Button type="submit" disabled={busy}>{busy ? "Updating…" : kind === "disconnect" ? "Disconnect" : "Register number"}</Button></DialogFooter></form></DialogContent></Dialog>;
}
