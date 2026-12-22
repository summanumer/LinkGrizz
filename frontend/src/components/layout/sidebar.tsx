"use client";
import Link from "next/link";
import {BrandLogo} from "@/components/brand-logo";
import {usePathname,useRouter} from "next/navigation";
import {useLocale,useTranslations} from "next-intl";
import {Home,Inbox,UsersRound,Send,Workflow,Sparkles,Moon,Sun,Languages,Settings,LogOut} from "lucide-react";
import {persistWorkspaceLocale} from "@/lib/preferences";
import {useTheme} from "@/hooks/use-theme";
import {useAuth} from "@/hooks/use-auth";
import {workspaceNavigation,workspaceLanguages} from "@/lib/navigation";
import {cn} from "@/lib/utils";
import {DropdownMenu,DropdownMenuTrigger,DropdownMenuContent,DropdownMenuItem,DropdownMenuSeparator} from "@/components/ui/dropdown-menu";
import {Tooltip,TooltipProvider,TooltipTrigger,TooltipContent} from "@/components/ui/tooltip";

const icons={home:Home,inbox:Inbox,subscribers:UsersRound,broadcast:Send,automation:Workflow,aiAgent:Sparkles};
const control="flex size-11 shrink-0 items-center justify-center rounded-xl text-[#bdc5bf] transition-colors hover:bg-white/10 hover:text-white focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#6ee7b7]";
const activeStyle="bg-[#047857] text-white hover:bg-[#065f46] hover:text-white";
function Tip({label,children}:{label:string;children:React.ReactElement}){return <Tooltip><TooltipTrigger render={children}/><TooltipContent role="tooltip" side="right" sideOffset={10}>{label}</TooltipContent></Tooltip>;}

export function Sidebar({onNavigate}:{onNavigate?:()=>void}){
 const path=usePathname();const router=useRouter();const locale=useLocale();const t=useTranslations("Workspace");const {mode,toggleMode}=useTheme();const {user,signOut}=useAuth();
 const name=user?.name??"";const initials=name.trim().split(/\s+/).slice(0,2).map(word=>word.charAt(0)).join("").toUpperCase()||"?";
 function language(code:string){persistWorkspaceLocale(code);router.refresh();}
 return <TooltipProvider delay={120}><div className="flex h-full min-h-0 flex-col items-center bg-[#111512] px-2 py-3 text-white">
  <Tip label="LinkGrizz home"><Link href="/dashboard" prefetch={false} onClick={onNavigate} aria-label="LinkGrizz home" className="mb-5 flex size-10 shrink-0 items-center justify-center rounded-xl border border-white/10 text-[#6ee7b7] hover:bg-white/5 focus-visible:outline-2 focus-visible:outline-[#6ee7b7]"><BrandLogo compact/></Link></Tip>
  <nav aria-label={t("navigation")} className="min-h-0 w-full flex-1 overflow-y-auto"><ul className="flex flex-col items-center gap-2">{workspaceNavigation.map(item=>{const Icon=icons[item.icon];const active=path===item.href||path.startsWith(item.href+"/");return <li key={item.key}><Tip label={t(item.key)}><Link href={item.href} prefetch={false} onClick={onNavigate} aria-label={t(item.key)} aria-current={active?"page":undefined} className={cn(control,active&&activeStyle)}><Icon className="size-5" strokeWidth={1.7}/><span className="sr-only">{t(item.key)}</span></Link></Tip></li>;})}</ul></nav>
  <div className="mt-3 flex w-full shrink-0 flex-col items-center gap-2 border-t border-white/10 pt-3">
   <Tip label={t(mode==="light"?"switchDark":"switchLight")}><button type="button" aria-label={t(mode==="light"?"switchDark":"switchLight")} className={control} onClick={toggleMode}>{mode==="light"?<Moon className="size-5" strokeWidth={1.7}/>:<Sun className="size-5" strokeWidth={1.7}/>}</button></Tip>
   <DropdownMenu><Tip label={t("language")}><DropdownMenuTrigger className={control} aria-label={t("language")}><Languages className="size-5" strokeWidth={1.7}/></DropdownMenuTrigger></Tip><DropdownMenuContent side="right" align="end" sideOffset={12} className="min-w-48">{workspaceLanguages.map(item=><DropdownMenuItem key={item.code} onClick={()=>language(item.code)} aria-current={locale===item.code?"true":undefined}>{item.label}<span className="ml-auto text-xs text-muted-foreground">{item.code.toUpperCase()}</span></DropdownMenuItem>)}</DropdownMenuContent></DropdownMenu>
   <Tip label={t("settings")}><Link href="/settings?tab=security" prefetch={false} onClick={onNavigate} aria-label={t("settings")} aria-current={path==="/settings"?"page":undefined} className={cn(control,path==="/settings"&&activeStyle)}><Settings className="size-5" strokeWidth={1.7}/></Link></Tip>
   <DropdownMenu><Tip label={name}><DropdownMenuTrigger className="mt-1 flex size-11 shrink-0 items-center justify-center rounded-xl bg-[#e9e2d3] text-sm font-semibold text-[#31372a] hover:bg-[#f5efdf] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#6ee7b7]" aria-label="Open account menu"><span aria-hidden="true">{initials}</span><span className="sr-only">{name}</span></DropdownMenuTrigger></Tip><DropdownMenuContent side="right" align="end" sideOffset={12} className="min-w-56"><div className="px-3 py-2"><p className="max-w-56 truncate text-sm font-medium">{name}</p><p className="max-w-56 truncate text-xs text-muted-foreground">{user?.email}</p></div><DropdownMenuSeparator/><DropdownMenuItem render={<Link href="/settings?tab=security" onClick={onNavigate}/>}><Settings className="size-4"/>{t("settings")}</DropdownMenuItem><DropdownMenuItem onClick={signOut}><LogOut className="size-4"/>{t("signOut")}</DropdownMenuItem></DropdownMenuContent></DropdownMenu>
  </div>
 </div></TooltipProvider>;
}
