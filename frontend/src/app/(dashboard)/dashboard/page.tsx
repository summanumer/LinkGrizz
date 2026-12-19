"use client";
import {useEffect,useState} from "react";
import {useRouter} from "next/navigation";
import {useLocale,useTranslations} from "next-intl";
import {CalendarDays} from "lucide-react";
import {apiResult} from "@/lib/api/client";
interface HomeResponse{displayName:string;currentDate:string;timeZone:string;}
type State={status:"loading"}|{status:"error"}|{status:"ready";home:HomeResponse};
export default function HomePage(){
 const t=useTranslations("Workspace");const locale=useLocale();const router=useRouter();const [state,setState]=useState<State>({status:"loading"});const [attempt,setAttempt]=useState(0);
 useEffect(()=>{let active=true;const controller=new AbortController();
  async function load(){const zone=Intl.DateTimeFormat().resolvedOptions().timeZone||"UTC";
   const response=await apiResult<HomeResponse>("/api/dashboard/home?"+new URLSearchParams({timeZone:zone}),{signal:controller.signal});
   if(!active)return;if(response.error?.status===401){router.replace("/login");return;}
   if(response.error||!response.data){setState({status:"error"});return;}setState({status:"ready",home:response.data});
  }void load();return()=>{active=false;controller.abort();};
 },[attempt,router]);
 return <section className="mx-auto w-full max-w-6xl px-6 py-14 sm:px-12 sm:py-20">
  {state.status==="loading"?<p role="status" className="text-sm text-muted-foreground">{t("loadingHome")}</p>:state.status==="error"?<div role="alert" className="space-y-4"><p>{t("homeError")}</p><button className="rounded-lg border px-4 py-2 text-sm" onClick={()=>{setState({status:"loading"});setAttempt(x=>x+1);}}>{t("retry")}</button></div>:<>
   <h1 className="break-words text-3xl font-semibold tracking-[-0.035em] text-foreground sm:text-[42px] sm:leading-tight">{t("hello",{name:state.home.displayName})}</h1>
   <div className="mt-5 flex items-start gap-2.5 text-sm text-muted-foreground"><CalendarDays className="mt-0.5 size-4 shrink-0" strokeWidth={1.7}/><time dateTime={state.home.currentDate}>{new Intl.DateTimeFormat(locale,{dateStyle:"full",timeZone:"UTC"}).format(new Date(state.home.currentDate+"T12:00:00Z"))}</time></div>
  </>}
 </section>;
}
