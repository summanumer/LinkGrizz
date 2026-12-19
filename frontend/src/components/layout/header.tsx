"use client";
import {usePathname} from "next/navigation";
import {useTranslations} from "next-intl";
import {Menu,House} from "lucide-react";
import {navigationForPath} from "@/lib/navigation";

export function Header({onOpenSidebar,sidebarOpen=false}:{onOpenSidebar?:()=>void;sidebarOpen?:boolean}){
 const path=usePathname();const t=useTranslations("Workspace");const current=navigationForPath(path)?.key??(path.startsWith("/settings")?"settings":"workspace");
 return <header className="flex h-20 shrink-0 items-center gap-3 border-b border-border/60 bg-card px-5 sm:px-8"><button type="button" aria-label={t("openMenu")} aria-expanded={sidebarOpen} onClick={onOpenSidebar} className="flex size-11 items-center justify-center rounded-xl hover:bg-accent lg:hidden"><Menu className="size-5"/></button><House className="hidden size-4 text-muted-foreground/60 sm:block"/><span className="hidden text-muted-foreground/40 sm:inline">/</span><span className="truncate text-sm font-medium text-foreground">{t(current)}</span></header>;
}
