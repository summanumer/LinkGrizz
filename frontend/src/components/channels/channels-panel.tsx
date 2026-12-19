"use client";

import { useCallback, useEffect, useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { ArrowLeft, MessageCircle, Plus } from "lucide-react";
import { Button } from "@/components/ui/button";
import { apiResult } from "@/lib/api/client";
import { CHANNELS_API, loadChannels, channelMutation, type Channel, type ChannelList, type MetaAppConfig } from "@/lib/api/channels";
import { ChannelForm } from "./channel-form";
import { ChannelManage, type ChannelAction } from "./channel-manage";
import { MetaAppSettings } from "./meta-app-settings";
import { ChannelConfirmation } from "./channel-confirmation";

async function queryChannelState() {
  const result = await loadChannels();
  const app = result.data?.canManage ? await apiResult<MetaAppConfig>("/api/workspace/meta-app") : null;
  return { result, app };
}

export function ChannelsPanel() {
  const router = useRouter(); const params = useSearchParams();
  const [data, setData] = useState<ChannelList | null>(null);
  const [meta, setMeta] = useState<MetaAppConfig | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [busy, setBusy] = useState<string | null>(null);
  const [form, setForm] = useState<Channel | "new" | null>(null);
  const [confirm, setConfirm] = useState<{ channel: Channel; action: "disconnect" | "register" } | null>(null);
  const selectedId = params.get("channel"); const picker = params.get("view") === "add";
  function go(id?: string, add = false) {
    const query = new URLSearchParams({ tab: "channels" }); if (id) query.set("channel", id); if (add) query.set("view", "add");
    document.getElementById("workspace-main")?.scrollTo({ top: 0 }); router.replace(`/settings?${query}`, { scroll: false });
  }
  const applyState = useCallback(({ result, app }: Awaited<ReturnType<typeof queryChannelState>>) => {
    if (result.error) { setError(result.error.message); return; }
    setData(result.data); setError(app?.error?.message ?? null); setMeta(app?.data ?? null);
  }, []);
  const refresh = useCallback(async () => { applyState(await queryChannelState()); }, [applyState]);
  useEffect(() => {
    let active = true; void queryChannelState().then(result => { if (active) applyState(result); });
    return () => { active = false; };
  }, [applyState]);
  async function action(channel: Channel, kind: ChannelAction, pin?: string) {
    setBusy(channel.id); setError(null); setNotice(null);
    const result = await channelMutation(`${CHANNELS_API}/${channel.id}/${kind}`, "POST", { expectedRevision: channel.revision, ...(pin ? { pin } : {}) });
    await refresh(); setBusy(null);
    if (result.error) { setError(result.error.message); return; }
    setConfirm(null); setNotice(kind === "test" ? "Credential check completed. Webhook receipt is shown separately." : kind === "disconnect" ? "Channel disconnected locally. Its history is preserved." : "Channel updated.");
  }
  const selected = data?.channels.find(channel => channel.id === selectedId);
  return <section className="min-w-0 space-y-6">
    {error && <div role="alert" className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-destructive/20 bg-destructive/5 p-4 text-sm text-destructive"><span>{error}</span><Button variant="outline" size="sm" onClick={() => void refresh()}>Reload channels</Button></div>}
    {notice && <p role="status" className="rounded-xl bg-primary/5 p-4 text-sm text-primary">{notice}</p>}
    {!data && !error && <p role="status" className="py-12 text-sm text-muted-foreground">Loading channels…</p>}
    {selectedId && data && (selected ? <ChannelManage channel={selected} meta={meta} canManage={data.canManage} busy={busy !== null} onBack={() => go()} onEdit={() => setForm(selected)} onAction={kind => void action(selected, kind)} onRefresh={refresh} onConfirm={kind => { setError(null); setConfirm({ channel: selected, action: kind }); }} /> : <div className="space-y-4"><p>Channel not found in this workspace.</p><Button variant="outline" onClick={() => go()}>All channels</Button></div>)}
    {!selectedId && picker && data && <div className="space-y-6">
      <div className="flex flex-wrap items-center gap-4"><Button variant="ghost" onClick={() => go()}><ArrowLeft />Channels</Button><h2 className="text-2xl font-semibold">Add a channel</h2></div>
      <p className="text-sm text-muted-foreground">Connect a Meta test number manually. You can add more numbers later.</p>
      <div className="max-w-sm rounded-2xl border border-border bg-gradient-to-br from-card via-card to-emerald-500/5 p-6"><div className="flex justify-between gap-4"><div><h3 className="text-lg font-semibold">WhatsApp</h3><p className="mt-2 text-sm leading-relaxed text-muted-foreground">Connect a WhatsApp Business number using your Meta app credentials.</p></div><WhatsAppMark /></div><p className="mt-6 rounded-lg bg-muted/60 p-3 text-xs leading-relaxed text-muted-foreground">Manual setup is available. Embedded Signup is not enabled yet.</p>{!data.providerConfigured && <p className="mt-3 text-sm text-amber-700 dark:text-amber-400">Save your Meta app settings on the Channels screen first.</p>}<div className="mt-6 flex justify-end border-t border-border pt-4"><Button variant="outline" disabled={!data.canManage || !data.providerConfigured} onClick={() => setForm("new")}>Connect WhatsApp</Button></div></div>
    </div>}
    {!selectedId && !picker && data && <>
      <header className="flex flex-wrap items-start justify-between gap-4 border-b border-border pb-6"><div className="min-w-0 flex-1 basis-64"><h2 className="text-2xl font-semibold">Channels</h2><p className="mt-2 text-sm text-muted-foreground">Connect the messaging channels you want in your workspace. You can add more than one.</p></div><Button disabled={!data.canManage} onClick={() => go(undefined, true)}><Plus />Add channel</Button></header>
      {!data.canManage && <p className="text-sm text-muted-foreground">You can view channels. An owner or administrator manages their connections.</p>}
      <div className="grid gap-4 min-[1400px]:grid-cols-3 sm:grid-cols-2">{data.channels.map(channel => <article key={channel.id} aria-label={channel.name} className="flex min-h-48 min-w-0 flex-col rounded-2xl border border-border bg-gradient-to-br from-card via-card to-emerald-500/5 p-5"><div className="flex justify-between gap-4"><div className="min-w-0"><h3 className="break-words font-semibold">{channel.name}</h3><p className="mt-2 text-sm text-muted-foreground">{channel.channelType === "whatsapp" ? "WhatsApp" : channel.channelType} · {channel.displayAddress ?? "Number not checked"}</p></div><WhatsAppMark /></div><div className="mt-auto flex flex-wrap items-center justify-between gap-3 border-t border-border pt-4"><span className="flex items-center gap-2 text-xs text-muted-foreground"><span className={`size-2 rounded-full ${!channel.enabled || channel.connectionStatus !== "valid" ? "bg-amber-500" : "bg-emerald-500"}`} />{!channel.enabled ? "Disabled" : channel.connectionStatus === "valid" ? "Credentials valid" : "Needs attention"}</span><Button variant="outline" size="sm" onClick={() => go(channel.id)}>Manage</Button></div></article>)}
        <div className="flex min-h-48 flex-col justify-between rounded-2xl border border-dashed border-border p-5"><p className="max-w-xs text-sm leading-relaxed text-muted-foreground">{data.channels.length ? "Reach customers on another WhatsApp number." : "No channels connected yet. Add your first WhatsApp test number."}</p><div className="mt-8 flex justify-end"><Button variant="outline" size="sm" disabled={!data.canManage} onClick={() => go(undefined, true)}>Browse channels</Button></div></div>
      </div>
      {data.canManage && meta && <details open={!meta.configured} className="group pt-3"><summary className="cursor-pointer text-sm font-medium">Meta app &amp; webhook settings</summary><div className="mt-4"><MetaAppSettings value={meta} onSaved={refresh} /></div></details>}
    </>}
    {form && <ChannelForm channel={form === "new" ? undefined : form} onClose={() => setForm(null)} onSaved={async () => { await refresh(); if (form === "new") go(); }} />}
    {confirm && <ChannelConfirmation channel={confirm.channel} kind={confirm.action} busy={busy !== null} error={error} onClose={() => setConfirm(null)} onConfirm={pin => action(confirm.channel, confirm.action, pin)} />}
  </section>;
}
function WhatsAppMark() { return <div aria-label="WhatsApp channel" className="flex size-12 shrink-0 items-center justify-center rounded-full bg-[#25D366] text-white"><MessageCircle className="size-7" /></div>; }
