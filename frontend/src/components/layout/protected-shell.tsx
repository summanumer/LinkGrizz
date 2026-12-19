"use client";
import {useEffect,useState} from "react";
import {useRouter,usePathname} from "next/navigation";
import {useTranslations} from "next-intl";
import {AuthProvider,useAuth} from "@/hooks/use-auth";
import {Sidebar} from "./sidebar";
import {Header} from "./header";
import {Sheet,SheetContent,SheetTitle,SheetDescription} from "@/components/ui/sheet";
function Shell({children}:{children:React.ReactNode}){
 const pathname=usePathname();const editor=/^\/automations\/flows\/[^/]+$/.test(pathname);
 const {user,loading,profileLoading,accountStatus}=useAuth();const router=useRouter();const t=useTranslations("Workspace");const [open,setOpen]=useState(false);
 useEffect(()=>{if(!loading&&!user)router.replace("/login");},[user,loading,router]);
 if(loading||!user||profileLoading)return <main className="p-8" role="status">{t("checkingSession")}</main>;
 if(accountStatus!=="ready")return <main className="p-8">{t("accountError")} <a className="underline" href="/login">{t("signIn")}</a></main>;
 return <div className="flex h-dvh overflow-hidden bg-background"><a href="#workspace-main" className="sr-only fixed left-4 top-4 z-[100] rounded-lg bg-primary p-3 text-primary-foreground focus:not-sr-only">{t("skip")}</a>
  <aside className="hidden w-16 shrink-0 border-r border-border/70 lg:block"><Sidebar/></aside>
  <Sheet open={open} onOpenChange={setOpen}><SheetContent side="left" className="w-20! max-w-[85vw] gap-0 border-white/10 bg-[#111512] p-0" showCloseButton={false}><SheetTitle className="sr-only">{t("navigation")}</SheetTitle><SheetDescription className="sr-only">{t("workspace")}</SheetDescription><Sidebar onNavigate={()=>setOpen(false)}/></SheetContent></Sheet>
  <div className="flex min-w-0 flex-1 flex-col"><div className={editor?"lg:hidden":undefined}><Header onOpenSidebar={()=>setOpen(true)} sidebarOpen={open}/></div><main id="workspace-main" tabIndex={-1} className="min-h-0 flex-1 overflow-y-auto focus:outline-none">{children}</main></div>
 </div>;
}
export function ProtectedShell({children}:{children:React.ReactNode}){return <AuthProvider><Shell>{children}</Shell></AuthProvider>;}
