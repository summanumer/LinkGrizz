"use client";
import {usePathname} from "next/navigation";
import {useTranslations} from "next-intl";
import {PanelsTopLeft} from "lucide-react";
import {moduleForPath} from "@/lib/module-availability";
import {navigationForPath} from "@/lib/navigation";
export function ModuleGate({children}:{children:React.ReactNode}){
 const path=usePathname();const feature=moduleForPath(path);const item=navigationForPath(path);const t=useTranslations("Workspace");
 if(feature?.available)return children;
 return <section className="flex min-h-full items-center justify-center p-8"><div className="w-full max-w-md rounded-2xl border border-border/70 bg-card p-9 text-center"><span className="mx-auto mb-6 flex size-12 items-center justify-center rounded-2xl bg-muted text-muted-foreground"><PanelsTopLeft className="size-5"/></span><p className="mb-3 text-[10px] font-semibold uppercase tracking-[0.15em] text-primary">{t("comingSoon")}</p><h1 className="text-2xl font-semibold tracking-tight">{item?t(item.key):feature?.name??t("workspace")}</h1><p className="mt-3 text-sm leading-6 text-muted-foreground">{t("placeholder")}</p></div></section>;
}
