"use client";
import {useState} from "react";
import {useRouter} from "next/navigation";
import Link from "next/link";
import {MessageCircle,ArrowLeft} from "lucide-react";
import {Dialog,DialogContent,DialogHeader,DialogTitle,DialogDescription} from "@/components/ui/dialog";
import {Button} from "@/components/ui/button";
import {Input} from "@/components/ui/input";
import {createFlow} from "@/lib/api/flows";
import type {Channel} from "@/lib/api/channels";

export function NewBotDialog({channels,open,onClose}:{channels:Channel[];open:boolean;onClose:()=>void}){
 const router=useRouter();const [step,setStep]=useState(1);const [ids,setIds]=useState<string[]>([]);const [name,setName]=useState("");const [busy,setBusy]=useState(false);const [error,setError]=useState("");
 const options=channels.filter(c=>c.channelType==="whatsapp");
 async function create(event:React.FormEvent){event.preventDefault();if(busy)return;setBusy(true);setError("");const result=await createFlow(name.trim(),ids);if(result.error){setError(result.error.message);setBusy(false);}else router.push(`/automations/flows/${result.data!.id}`);}
 return <Dialog open={open} onOpenChange={value=>{if(!value&&!busy)onClose();}}><DialogContent className="sm:max-w-xl"><DialogHeader><DialogTitle>{step===1?"Where should it answer?":"Which WhatsApp numbers?"}</DialogTitle><DialogDescription>{step===1?"Choose the channel for your bot.":"Select the connected numbers this bot should use."}</DialogDescription></DialogHeader>
 {step===1?<div className="grid gap-3 sm:grid-cols-2"><button type="button" onClick={()=>setStep(2)} className="rounded-2xl border border-emerald-600/30 bg-emerald-500/5 p-6 text-left hover:border-emerald-600"><MessageCircle className="mb-4 size-8 text-emerald-600"/><strong className="block">WhatsApp</strong><span className="mt-2 block text-sm text-muted-foreground">Conversations on your connected business numbers</span></button><div className="rounded-2xl border border-border p-6 text-muted-foreground"><strong>More channels</strong><p className="mt-2 text-sm">Coming later</p></div></div>:<form onSubmit={create} className="space-y-5"><Button type="button" variant="ghost" disabled={busy} onClick={()=>setStep(1)}><ArrowLeft className="size-4"/>Back</Button><div className="space-y-2"><label htmlFor="new-bot-name" className="text-sm font-medium">Bot name</label><Input id="new-bot-name" value={name} onChange={e=>setName(e.target.value)} maxLength={100} required disabled={busy} placeholder="e.g. Welcome bot" autoFocus/></div><fieldset disabled={busy} className="max-h-64 space-y-2 overflow-y-auto"><legend className="mb-2 text-sm font-medium">WhatsApp numbers</legend>{options.length===0?<p className="text-sm text-muted-foreground">No numbers configured. <Link href="/settings?tab=channels" className="text-primary underline">Connect a WhatsApp number</Link> first.</p>:options.map(c=><label key={c.id} className="flex cursor-pointer items-center gap-3 rounded-xl border border-border p-3"><input type="checkbox" checked={ids.includes(c.id)} onChange={e=>setIds(current=>e.target.checked?[...current,c.id]:current.filter(id=>id!==c.id))}/><MessageCircle className="size-5 shrink-0 text-emerald-600"/><span className="min-w-0"><span className="block break-words text-sm font-medium">{c.name}</span><span className="block text-xs text-muted-foreground">{c.displayAddress||"Number details unavailable"}{!c.enabled?" · Disconnected":""}</span></span></label>)}</fieldset>{error&&<p role="alert" className="text-sm text-destructive">{error}</p>}<div className="flex justify-end"><Button type="submit" disabled={busy||!name.trim()||ids.length===0}>{busy?"Creating...":"Create bot"}</Button></div></form>}
 </DialogContent></Dialog>;
}
