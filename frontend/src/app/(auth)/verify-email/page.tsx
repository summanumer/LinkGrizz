"use client";
import {useState} from "react";import Link from "next/link";
import {authClient} from "@/lib/auth/client";import {useActionToken} from "@/hooks/use-action-token";
import {Button} from "@/components/ui/button";
export default function VerifyEmailPage(){
 const token=useActionToken();const [busy,setBusy]=useState(false);const [done,setDone]=useState(false);const [error,setError]=useState("");
 async function verify(){setBusy(true);setError("");const result=await authClient.verifyEmail({token});setBusy(false);
  if(result.error)setError(result.error.message);else{setDone(true);window.history.replaceState(null,"",window.location.pathname);}}
 return <main className="flex min-h-screen items-center justify-center p-6"><section className="w-full max-w-md space-y-4 rounded-xl border p-6"><h1 className="text-xl font-semibold">Verify email</h1>
 {done?<p role="status">Your email has been verified.</p>:<>{!token&&<p role="alert">This verification link is invalid. Request a new link in Security settings.</p>}{error&&<p role="alert">{error}</p>}<Button disabled={!token||busy} onClick={verify}>{busy?"Verifying…":"Verify email"}</Button></>}
 <p><Link className="underline" href="/settings?tab=security">Security settings</Link> · <Link className="underline" href="/login">Sign in</Link></p></section></main>;
}
