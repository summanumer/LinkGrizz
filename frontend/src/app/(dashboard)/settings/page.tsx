"use client";

import { Suspense } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { MessageCircle, ShieldCheck, ContactRound } from "lucide-react";
import { ContactFieldsPanel } from "@/components/settings/contact-fields-panel";
import { ChannelsPanel } from "@/components/channels/channels-panel";
import { SecurityPanel } from "@/components/settings/security-panel";

export default function SettingsPage() {
  return (
    <Suspense
      fallback={
        <p className="text-sm text-muted-foreground">Loading settings…</p>
      }
    >
      <SettingsContent />
    </Suspense>
  );
}
function SettingsContent() {
  const params = useSearchParams();
  const router = useRouter();
  const selected = params.get("tab");
  const fields = selected === "contact-fields";
  const channels = selected === "channels" || selected === "whatsapp";
  function select(tab: string) {
    router.replace(`/settings?tab=${tab}`, { scroll: false });
  }
  return (
    <div className="space-y-7 p-5 sm:p-8">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight">Settings</h1>
        <p className="mt-2 text-sm text-muted-foreground">
          Manage workspace connections, contact fields and account security.
        </p>
      </div>
      <div className="grid min-w-0 gap-7 lg:grid-cols-[200px_minmax(0,1fr)]">
        <nav
          aria-label="Settings sections"
          className="flex gap-3 overflow-x-auto border-b border-border pb-4 lg:block lg:space-y-7 lg:border-b-0 lg:border-r lg:pb-0 lg:pr-5"
        >
          <div className="min-w-36">
            <p className="mb-2 px-3 text-xs font-medium uppercase tracking-wider text-muted-foreground">
              Workspace
            </p>
            <button
              type="button"
              onClick={() => select("channels")}
              aria-current={channels ? "page" : undefined}
              className={`flex w-full items-center gap-2 rounded-lg px-3 py-2.5 text-sm ${channels ? "bg-primary/10 font-medium text-primary" : "text-muted-foreground hover:bg-muted"}`}
            >
              <MessageCircle className="size-4" />
              Channels
            </button>
          </div>
          <div className="min-w-36">
            <p className="mb-2 px-3 text-xs font-medium uppercase tracking-wider text-muted-foreground">
              Inbox
            </p>
            <button
              type="button"
              onClick={() => select("contact-fields")}
              aria-current={fields ? "page" : undefined}
              className={`flex w-full items-center gap-2 rounded-lg px-3 py-2.5 text-sm ${fields ? "bg-emerald-50 font-medium text-emerald-700" : "text-muted-foreground hover:bg-muted"}`}
            >
              <ContactRound className="size-4" />
              Contact fields
            </button>
          </div>
          <div className="min-w-36">
            <p className="mb-2 px-3 text-xs font-medium uppercase tracking-wider text-muted-foreground">
              Account
            </p>
            <button
              type="button"
              onClick={() => select("security")}
              aria-current={!channels && !fields ? "page" : undefined}
              className={`flex w-full items-center gap-2 rounded-lg px-3 py-2.5 text-sm ${!channels && !fields ? "bg-primary/10 font-medium text-primary" : "text-muted-foreground hover:bg-muted"}`}
            >
              <ShieldCheck className="size-4" />
              Login &amp; security
            </button>
          </div>
        </nav>
        <div className="min-w-0">
          {fields ? (
            <ContactFieldsPanel />
          ) : channels ? (
            <ChannelsPanel />
          ) : (
            <SecurityPanel />
          )}
        </div>
      </div>
    </div>
  );
}
