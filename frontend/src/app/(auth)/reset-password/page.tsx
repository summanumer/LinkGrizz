"use client";
import {useState} from "react";
import Link from "next/link";
import {authClient} from "@/lib/auth/client";
import {useActionToken} from "@/hooks/use-action-token";
import {Button} from "@/components/ui/button";
import {Input} from "@/components/ui/input";
import {Label} from "@/components/ui/label";
import {Card,CardHeader,CardTitle,CardContent} from "@/components/ui/card";
export default function ResetPasswordPage(){
 const token=useActionToken();const [password,setPassword]=useState("");const [confirmation,setConfirmation]=useState("");
 const [error,setError]=useState("");const [saving,setSaving]=useState(false);const [done,setDone]=useState(false);
 async function submit(event:React.FormEvent){event.preventDefault();setError("");
  if(password!==confirmation){setError("Passwords must match.");return;}
  setSaving(true);const result=await authClient.resetPassword({token,newPassword:password});setSaving(false);
  if(result.error)setError(result.error.message);else{setPassword("");setConfirmation("");setDone(true);window.history.replaceState(null,"",window.location.pathname);}
 }
 return <div className="flex min-h-screen items-center justify-center px-4"><Card className="w-full max-w-md"><CardHeader><CardTitle>Reset password</CardTitle></CardHeader><CardContent>
 {done?<p role="status">Your password has been updated. All sessions have been signed out. <Link className="underline" href="/login">Sign in</Link></p>:<form onSubmit={submit} className="space-y-4">
 {!token&&<p role="alert">This reset link is invalid. Request a new link.</p>}{error&&<p role="alert">{error}</p>}
 <Label htmlFor="new-password">New password</Label><Input id="new-password" type="password" autoComplete="new-password" minLength={8} maxLength={72} required disabled={!token||saving} value={password} onChange={e=>setPassword(e.target.value)}/>
 <Label htmlFor="confirm-password">Confirm password</Label><Input id="confirm-password" type="password" autoComplete="new-password" minLength={8} maxLength={72} required disabled={!token||saving} value={confirmation} onChange={e=>setConfirmation(e.target.value)}/>
 <Button type="submit" disabled={saving||!token}>{saving?"Saving…":"Reset password"}</Button><p><Link href="/forgot-password" className="underline">Request another link</Link></p></form>}
 </CardContent></Card></div>;
}
