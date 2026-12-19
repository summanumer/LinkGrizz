"use client";

import { useRef, useState } from "react";
import {
  MessageSquareText,
  Rows3,
  ListChecks,
  PanelsTopLeft,
  ShoppingBag,
  ContactRound,
  MapPin,
  Workflow,
  CalendarCheck,
  GitBranch,
  type LucideIcon,
} from "lucide-react";
import { outgoing } from "./graph-paths";
import type { FlowDraft } from "@/lib/api/flows";

/** Local undo history. Saved revisions form a new baseline; never replay a stale server revision. */
export function useBotHistory() {
  const [past, setPast] = useState<FlowDraft[]>([]),
    [future, setFuture] = useState<FlowDraft[]>([]);
  const group = useRef({ key: "", time: 0 });
  function remember(flow: FlowDraft, key = "") {
    const now = Date.now();
    if (!key || key !== group.current.key || now - group.current.time > 700)
      setPast((p) => [...p.slice(-79), structuredClone(flow)]);
    group.current = { key, time: now };
    setFuture([]);
  }
  function undo(current: FlowDraft) {
    const previous = past.at(-1);
    if (!previous) return null;
    setPast((p) => p.slice(0, -1));
    setFuture((f) => [...f, structuredClone(current)]);
    group.current = { key: "", time: 0 };
    return previous;
  }
  function redo(current: FlowDraft) {
    const next = future.at(-1);
    if (!next) return null;
    setFuture((f) => f.slice(0, -1));
    setPast((p) => [...p, structuredClone(current)]);
    group.current = { key: "", time: 0 };
    return next;
  }
  function reset() {
    setPast([]);
    setFuture([]);
    group.current = { key: "", time: 0 };
  }
  return {
    remember,
    undo,
    redo,
    reset,
    canUndo: past.length > 0,
    canRedo: future.length > 0,
  };
}

export interface BotIssue {
  key: string;
  message: string;
}
/** Helpful draft checks. Java remains the authority when activating. */
export function checkBot(flow: FlowDraft, keywords: string): BotIssue[] {
  const issues: BotIssue[] = [];
  const start = flow.nodes.find((n) => n.type === "start");
  if (!flow.channelIds.length)
    issues.push({
      key: start?.key ?? "",
      message: "Choose a WhatsApp number.",
    });
  if (flow.triggerType === "manual")
    issues.push({
      key: start?.key ?? "",
      message: "Choose an incoming-message trigger.",
    });
  if (
    flow.triggerType === "keyword" &&
    !keywords.split(",").some((k) => k.trim())
  )
    issues.push({
      key: start?.key ?? "",
      message: "Add a keyword, or choose their first message.",
    });
  const seen = new Set<string>(),
    active = new Set<string>();
  let cycle = "";
  function walk(key: string) {
    if (active.has(key)) {
      cycle = key;
      return;
    }
    if (seen.has(key)) return;
    const node = flow.nodes.find((n) => n.key === key);
    if (!node) return;
    seen.add(key);
    active.add(key);
    outgoing(node).filter(Boolean).forEach(walk);
    active.delete(key);
  }
  if (start) walk(start.key);
  if (cycle)
    issues.push({
      key: cycle,
      message: "Remove the loop in this conversation.",
    });
  for (const node of flow.nodes) {
    if (node.type !== "start" && !seen.has(node.key))
      issues.push({ key: node.key, message: "Nothing leads to this step." });
    if (
      node.type === "send_media" &&
      (!node.media || (!node.media.assetId && !node.media.url?.trim()))
    )
      issues.push({ key: node.key, message: "Choose a file or media URL." });
    if (node.type === "send_link_button") {
      if (!node.text.trim())
        issues.push({ key: node.key, message: "Write the message." });
      if (!node.linkButton?.buttonText.trim())
        issues.push({ key: node.key, message: "Add button text." });
      if (!node.linkButton?.url?.trim())
        issues.push({ key: node.key, message: "Add a link URL." });
      if (
        node.linkButton?.footer &&
        !node.linkButton.footer.includes("{{") &&
        node.linkButton.footer.length > 60
      )
        issues.push({
          key: node.key,
          message: "Footer must fit 60 characters.",
        });
    }
    if (node.type === "ask_buttons") {
      if (!node.text.trim())
        issues.push({ key: node.key, message: "Write the prompt." });
      const b = node.buttons;
      if (
        !b ||
        !b.choices.length ||
        b.choices.length > 3 ||
        b.choices.some((c) => !c.label.trim() || c.label.length > 20) ||
        new Set(b.choices.map((c) => c.label)).size !== b.choices.length
      )
        issues.push({
          key: node.key,
          message: "Add 1–3 unique reply buttons, up to 20 characters each.",
        });
      if (b?.choices.some((c) => !c.nextNodeKey))
        issues.push({ key: node.key, message: "Connect each button’s path." });
      if (b?.header && !b.header.assetId && !b.header.url?.trim())
        issues.push({
          key: node.key,
          message: "Choose header media or remove it.",
        });
    }
    if (node.type === "ask_question") {
      if (!node.text.trim())
        issues.push({ key: node.key, message: "Write the question." });
      if (!node.question?.variable.match(/^[a-z][a-z0-9_]{0,49}$/))
        issues.push({
          key: node.key,
          message:
            "Choose an answer variable using lowercase letters, numbers and underscores.",
        });
      if (!node.question?.invalidReply.trim())
        issues.push({ key: node.key, message: "Add an invalid-answer reply." });
      if (
        node.question?.expected === "choice" &&
        (!node.question.options.length ||
          node.question.options.some((o) => !o.trim()) ||
          new Set(node.question.options).size !== node.question.options.length)
      )
        issues.push({
          key: node.key,
          message: "Add unique, nonempty choices.",
        });
    }
    if (node.type === "http_request") {
      const c = node.httpRequest;
      if (!c?.url.trim())
        issues.push({ key: node.key, message: "Add the address to send to." });
      if (!c?.successNodeKey || !c.failureNodeKey)
        issues.push({
          key: node.key,
          message: "Connect both Success and Failure paths.",
        });
      if (c?.headers.some((h) => !h.name.trim() || !h.value.trim()))
        issues.push({
          key: node.key,
          message: "Complete every header name and value.",
        });
      if (c?.mappings.some((m) => !m.path.trim() || !m.name.trim()))
        issues.push({
          key: node.key,
          message: "Complete each response path and destination.",
        });
      if (
        c &&
        new Set(c.mappings.map((m) => m.target + ":" + m.name)).size !==
          c.mappings.length
      )
        issues.push({
          key: node.key,
          message: "Use unique mapping destinations.",
        });
      if (c?.bodyType === "custom" && !["GET", "HEAD"].includes(c.method)) {
        try {
          JSON.parse(c.body);
        } catch {
          issues.push({ key: node.key, message: "Write valid custom JSON." });
        }
      }
    }
    if (node.type === "send_message" && !node.text.trim())
      issues.push({ key: node.key, message: "Write the message." });
    if (
      node.type !== "end" &&
      node.type !== "http_request" &&
      !node.nextNodeKey
    )
      issues.push({ key: node.key, message: "Connect the next step to it." });
  }
  if (
    !flow.nodes.some((n) =>
      [
        "http_request",
        "send_message",
        "send_media",
        "send_link_button",
        "ask_question",
        "ask_buttons",
      ].includes(n.type),
    )
  )
    issues.push({ key: start?.key ?? "", message: "Add a message step." });
  return issues;
}

export function MessageStepIcon({
  className = "size-5",
}: {
  className?: string;
}) {
  return (
    <span className="relative inline-flex text-sky-700 dark:text-sky-400">
      <MessageSquareText className={className} strokeWidth={1.8} />
      <span className="absolute -bottom-0.5 -right-0.5 size-1.5 rounded-full bg-sky-600 ring-2 ring-card" />
    </span>
  );
}

export const futureSteps: { label: string; icon: LucideIcon; group: number }[] =
  [
    { label: "Send a list", icon: Rows3, group: 1 },
    { label: "Multiple choice", icon: ListChecks, group: 1 },
    { label: "Send cards", icon: PanelsTopLeft, group: 1 },
    { label: "Catalogue", icon: ShoppingBag, group: 1 },
    { label: "Contact", icon: ContactRound, group: 1 },
    { label: "Location", icon: MapPin, group: 1 },
    { label: "Run another flow", icon: Workflow, group: 1 },
    { label: "Schedule", icon: CalendarCheck, group: 1 },
    { label: "Condition", icon: GitBranch, group: 2 },
  ];
