"use client";
import {useState} from "react";import {useTranslations} from "next-intl";
import {useAuth} from "@/hooks/use-auth";import {authClient} from "@/lib/auth/client";
import {Button} from "@/components/ui/button";
import {Card,CardHeader,CardTitle,CardContent} from "@/components/ui/card";
export function VerificationCard(){const {user}=useAuth();const t=useTranslations("SecurityVerification");const [busy,setBusy]=useState(false);const [message,setMessage]=useState("");
 async function send(){setBusy(true);const result=await authClient.sendVerificationEmail();setMessage(result.error?.message??t("prepared"));setBusy(false);}
 return <Card><CardHeader><CardTitle>{t("title")}</CardTitle></CardHeader><CardContent className="space-y-3"><p>{user?.email}</p><p>{user?.emailVerified?t("verified"):t("unverified")}</p>
 {!user?.emailVerified&&<Button disabled={busy} onClick={send}>{busy?t("sending"):t("send")}</Button>}{message&&<p role="status">{message}</p>}</CardContent></Card>;
}
