"use client";
import { useEffect, useState } from "react";
import Link from "next/link";
import {
  ArrowLeft,
  Save,
  Play,
  Pause,
  Trash2,
  SlidersHorizontal,
  CheckCircle2,
  MessageCircle,
  NotebookPen,
  TriangleAlert,
  Undo2,
  Redo2,
  ArrowDownUp,
  ChevronDown,
  X,
  Info,
  Plus,
  Minus,
  ImageIcon,
  RectangleEllipsis,
  Rows3,
  MessageSquareQuote,
} from "lucide-react";
import { useAuth } from "@/hooks/use-auth";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import {
  loadFlow,
  saveFlow,
  setBotActive,
  type FlowDraft,
  type FlowTrigger,
  type BotNode,
  type MatchMode,
} from "@/lib/api/flows";
import { loadChannels, type Channel } from "@/lib/api/channels";
import {
  Dialog,
  DialogContent,
  DialogTitle,
  DialogDescription,
} from "@/components/ui/dialog";
import { useBotHistory, checkBot, MessageStepIcon } from "./bot-editor-tools";
import { LinkButtonSettings } from "./link-button-settings";
import { ReplyStepActions } from "./reply-step-actions";
import { MediaStepSettings } from "./media-step-settings";
import { ButtonsSettings } from "./buttons-settings";
import {
  availableVariables as graphVariables,
  disconnect,
} from "./graph-paths";
import { QuestionSettings } from "./question-settings";
import { VariablePicker, FlowVariablesContext } from "./variable-picker";
import { HttpRequestSettings, HttpStepIcon } from "./http-request-settings";
import { BotCanvas } from "./bot-canvas";

export function FlowEditor({ id }: { id: string }) {
  const { accountRole } = useAuth();
  const [flow, setFlow] = useState<FlowDraft | null>(null);
  const [channels, setChannels] = useState<Channel[]>([]);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [busy, setBusy] = useState(false);
  const [dirty, setDirty] = useState(false);
  const [keywords, setKeywords] = useState("");
  const [selected, setSelected] = useState("start");
  const [inspector, setInspector] = useState(true);
  const [uploadBusy, setUploadBusy] = useState(false);
  const [descriptionOpen, setDescriptionOpen] = useState(false);
  const [descriptionDraft, setDescriptionDraft] = useState("");
  const [showIssues, setShowIssues] = useState(false);
  const history = useBotHistory();
  useEffect(() => {
    let cancelled = false;
    Promise.all([loadFlow(id), loadChannels()]).then(([bot, targets]) => {
      if (cancelled) return;
      if (bot.error || targets.error)
        setError(bot.error?.message ?? targets.error!.message);
      else {
        setFlow(bot.data);
        setChannels(targets.data!.channels);
        setKeywords(bot.data!.keywords.join(", "));
        setSelected(bot.data!.nodes.find((n) => n.type === "start")?.key ?? "");
      }
    });
    return () => {
      cancelled = true;
    };
  }, [id]);
  useEffect(() => {
    if (!dirty) return;
    const warn = (event: BeforeUnloadEvent) => {
      event.preventDefault();
    };
    window.addEventListener("beforeunload", warn);
    return () => window.removeEventListener("beforeunload", warn);
  }, [dirty]);
  const canManage = !!accountRole && accountRole !== "viewer";
  const disabled =
    busy || uploadBusy || !canManage || flow?.status === "active";
  function change(patch: Partial<FlowDraft>, group = "") {
    if (!flow || disabled) return;
    history.remember(
      { ...flow, keywords: keywords.split(",").map((k) => k.trim()) },
      group,
    );
    setFlow({ ...flow, ...patch });
    setDirty(true);
    setNotice("");
  }
  function travel(direction: "undo" | "redo") {
    if (!flow || disabled) return;
    const restored = history[direction]({
      ...flow,
      keywords: keywords.split(",").map((k) => k.trim()),
    });
    if (!restored) return;
    setFlow({ ...restored, revision: flow.revision });
    setKeywords(restored.keywords.join(", "));
    if (!restored.nodes.some((n) => n.key === selected))
      setSelected(restored.nodes.find((n) => n.type === "start")?.key ?? "");
    setDirty(true);
    setNotice("");
    setError("");
  }
  function changeStep(patch: Partial<BotNode>) {
    if (flow)
      change(
        {
          nodes: flow.nodes.map((n) =>
            n.key === selected ? { ...n, ...patch } : n,
          ),
        },
        Object.keys(patch).length === 1 && "text" in patch
          ? `text:${selected}`
          : "",
      );
  }
  async function save() {
    if (!flow || disabled) return;
    setBusy(true);
    setError("");
    const result = await saveFlow({
      ...flow,
      keywords:
        flow.triggerType === "keyword"
          ? keywords
              .split(",")
              .map((k) => k.trim())
              .filter(Boolean)
          : [],
    });
    if (result.error) setError(result.error.message);
    else {
      setFlow(result.data);
      history.reset();
      setDirty(false);
      setNotice("Draft saved.");
    }
    setBusy(false);
  }
  async function toggle() {
    if (!flow || busy || dirty) return;
    setBusy(true);
    setError("");
    setNotice("");
    const active = flow.status !== "active";
    const result = await setBotActive(flow.id, flow.revision, active);
    if (result.error) setError(result.error.message);
    else {
      setFlow(result.data);
      history.reset();
      setNotice(
        active
          ? "Bot active. It will answer matching incoming messages on its selected numbers."
          : "Bot paused. You can edit its steps now.",
      );
    }
    setBusy(false);
  }
  if (!flow)
    return (
      <section className="p-8">
        <Link href="/automations" className="text-primary">
          All bots
        </Link>
        <p role={error ? "alert" : "status"} className="mt-4">
          {error || "Loading bot..."}
        </p>
      </section>
    );
  const availableVariables = graphVariables(flow.nodes, selected);
  const node = flow.nodes.find((n) => n.key === selected);
  const issues = checkBot(flow, keywords);
  const issueSteps = new Set(issues.map((i) => i.key)).size;
  const nodeIssues = issues.filter((i) => i.key === selected);
  return (
    <FlowVariablesContext.Provider
      value={Array.from(availableVariables).map((key) => ({
        key: `flow.${key}`,
        label: key,
        group: "Flow variables",
        type: "text",
      }))}
    >
      <section
        className="flex min-h-full flex-col bg-background lg:h-full lg:min-h-0"
        aria-label="Bot builder"
      >
        <header className="flex min-h-20 flex-wrap items-center justify-between gap-3 border-b border-border px-4 py-3 md:px-6">
          <div className="flex min-w-0 items-center gap-5">
            <Link
              href="/automations"
              className="inline-flex shrink-0 items-center gap-2 text-sm text-muted-foreground"
              onClick={(e) => {
                if (dirty && !window.confirm("Leave without saving this bot?"))
                  e.preventDefault();
              }}
            >
              <ArrowLeft className="size-4" />
              All bots
            </Link>
            <h1 className="max-w-56 truncate border-l border-border pl-5 text-base font-semibold">
              {flow.name}
            </h1>
            <p className="hidden text-xs text-muted-foreground sm:block">
              {flow.status === "active" ? "Active" : "Inactive"}
              {dirty ? " · Unsaved changes" : ""}
            </p>
          </div>
          <div className="flex items-center gap-2">
            <span className="mr-2 hidden items-center gap-1 text-xs text-muted-foreground xl:flex">
              <CheckCircle2 className="size-4" />
              {dirty ? "Unsaved" : "Saved"}
            </span>
            <Button
              variant="outline"
              disabled={disabled || !dirty || !flow.name.trim()}
              onClick={save}
            >
              <Save className="size-4" />
              {busy ? "Working..." : "Save draft"}
            </Button>
            <Button
              disabled={busy || uploadBusy || dirty || !canManage}
              onClick={toggle}
            >
              {flow.status === "active" ? (
                <Pause className="size-4" />
              ) : (
                <Play className="size-4" />
              )}
              {flow.status === "active" ? "Pause bot" : "Activate bot"}
            </Button>
          </div>
        </header>
        <div className="flex min-h-16 flex-wrap items-center justify-between gap-3 border-b border-border bg-card px-4 py-3 md:px-6">
          <button
            type="button"
            className="flex items-center gap-2 rounded-lg border border-border px-3 py-2 text-left text-xs hover:bg-muted"
            onClick={() => setInspector(true)}
          >
            <MessageCircle className="size-4 text-emerald-600" />
            <span>
              <span className="block text-muted-foreground">
                Runs on WhatsApp
              </span>
              <strong>
                {channels
                  .filter((c) => flow.channelIds.includes(c.id))
                  .map((c) => c.displayAddress || c.name)
                  .join(", ") || "Choose a number"}
              </strong>
            </span>
          </button>
          <Button
            size="sm"
            variant="outline"
            className="rounded-full"
            onClick={() => {
              setDescriptionDraft(flow.description ?? "");
              setDescriptionOpen(true);
            }}
          >
            <NotebookPen className="size-4" />
            {flow.description ? "Edit description" : "Add a description"}
          </Button>
          <div className="flex-1" />
          <Button
            size="sm"
            variant="outline"
            className={`rounded-full ${issues.length ? "border-red-300 bg-red-50 text-red-600 hover:bg-red-100 dark:bg-red-950/30" : "border-emerald-200 text-emerald-700"}`}
            aria-expanded={showIssues}
            onClick={() => setShowIssues(!showIssues)}
          >
            {issues.length ? (
              <TriangleAlert className="size-4" />
            ) : (
              <CheckCircle2 className="size-4" />
            )}
            {issues.length
              ? `${issueSteps} ${issueSteps === 1 ? "step" : "steps"} to check`
              : flow.status === "active"
                ? "All steps checked"
                : "Ready to activate"}
            <ChevronDown className="size-3" />
          </Button>
          <div className="flex items-center gap-1 border-r border-border pr-3">
            <Button
              aria-label="Undo"
              title="Undo"
              size="icon-sm"
              variant="outline"
              className="rounded-full"
              disabled={disabled || !history.canUndo}
              onClick={() => travel("undo")}
            >
              <Undo2 className="size-4" />
            </Button>
            <Button
              aria-label="Redo"
              title="Redo"
              size="icon-sm"
              variant="outline"
              className="rounded-full"
              disabled={disabled || !history.canRedo}
              onClick={() => travel("redo")}
            >
              <Redo2 className="size-4" />
            </Button>
          </div>
          <Button
            size="sm"
            variant="outline"
            className="rounded-full"
            disabled={disabled}
            onClick={() => {
              const ordered: BotNode[] = [];
              const seen = new Set<string>();
              let next = flow.nodes.find((n) => n.type === "start");
              while (next && !seen.has(next.key)) {
                ordered.push(next);
                seen.add(next.key);
                next = flow.nodes.find((n) => n.key === next!.nextNodeKey);
              }
              ordered.push(...flow.nodes.filter((n) => !seen.has(n.key)));
              change({
                nodes: ordered.map((n, index) => ({
                  ...n,
                  x: 80 + index * 400,
                  y: 100,
                })),
              });
            }}
          >
            <ArrowDownUp className="size-4" />
            Tidy up
          </Button>
          <Button
            size="sm"
            variant="outline"
            aria-expanded={inspector}
            onClick={() => setInspector(!inspector)}
          >
            <SlidersHorizontal className="size-4" />
            Step settings
          </Button>
        </div>
        {showIssues && (
          <div
            role="region"
            aria-label="Steps to check"
            className="max-h-40 shrink-0 overflow-y-auto border-b border-border bg-card px-6 py-3"
          >
            <h2 className="mb-2 text-xs font-semibold uppercase tracking-wide text-muted-foreground">
              Steps to check
            </h2>
            {issues.length ? (
              issues.map((issue, index) => (
                <button
                  key={index}
                  type="button"
                  className="flex w-full items-center gap-2 rounded-md px-2 py-1.5 text-left text-sm hover:bg-muted"
                  onClick={() => {
                    setSelected(issue.key);
                    setInspector(true);
                  }}
                >
                  <Info className="size-4 shrink-0 text-amber-600" />
                  {flow.nodes.find((n) => n.key === issue.key)?.type ===
                  "send_message"
                    ? "Send message: "
                    : ""}
                  {issue.message}
                </button>
              ))
            ) : (
              <p className="text-sm text-emerald-700">
                All steps are connected and ready. Save changes before
                activating.
              </p>
            )}
          </div>
        )}
        <Dialog open={descriptionOpen} onOpenChange={setDescriptionOpen}>
          <DialogContent>
            <DialogTitle>Bot description</DialogTitle>
            <DialogDescription>
              A short note about what this bot does.
            </DialogDescription>
            <label className="space-y-2 text-sm">
              Description
              <Textarea
                aria-label="Description"
                disabled={disabled}
                maxLength={1000}
                rows={4}
                value={descriptionDraft}
                onChange={(e) => setDescriptionDraft(e.target.value)}
              />
            </label>
            <Button
              onClick={() => {
                if (!disabled && descriptionDraft !== (flow.description ?? ""))
                  change({ description: descriptionDraft });
                setDescriptionOpen(false);
              }}
            >
              Done
            </Button>
          </DialogContent>
        </Dialog>
        {flow.status === "active" && (
          <p className="border-b border-emerald-600/20 bg-emerald-500/5 px-6 py-2 text-sm">
            This bot is active. Pause it before editing. A reply already being
            sent may still complete.
          </p>
        )}
        {error && (
          <div
            role="alert"
            className="rounded-xl border border-destructive/30 p-3 text-sm"
          >
            {error}{" "}
            <Button
              variant="outline"
              size="sm"
              onClick={() => {
                if (
                  !dirty ||
                  window.confirm("Reload and discard unsaved changes?")
                )
                  window.location.reload();
              }}
            >
              Reload bot
            </Button>
          </div>
        )}
        {notice && (
          <p
            role="status"
            className="border-b border-border px-6 py-2 text-sm text-primary"
          >
            {notice}
          </p>
        )}
        <div
          className={`grid min-h-0 min-w-0 flex-1 ${inspector ? "lg:grid-cols-[minmax(0,1fr)_380px]" : "grid-cols-1"}`}
        >
          <BotCanvas
            nodes={flow.nodes}
            selected={selected}
            keywords={
              flow.triggerType === "keyword"
                ? keywords
                : flow.triggerType === "first_inbound_message"
                  ? "Their first message"
                  : "Manual trigger"
            }
            disabled={disabled}
            channelName={channels
              .filter((c) => flow.channelIds.includes(c.id))
              .map((c) => c.name)
              .join(", ")}
            onSelect={(key) => {
              setSelected(key);
              setInspector(true);
            }}
            onChange={(nodes, group) => change({ nodes }, group)}
          />
          {inspector && (
            <aside
              aria-label="Step settings"
              className="min-h-0 min-w-0 space-y-5 overflow-y-auto border-l border-border bg-card p-5"
            >
              <div className="flex items-start gap-3 border-b border-border pb-5">
                {[
                  "send_message",
                  "http_request",
                  "send_media",
                  "send_link_button",
                  "ask_question",
                  "ask_buttons",
                ].includes(node?.type ?? "") && (
                  <span className="rounded-lg border border-border p-2">
                    {node?.type === "http_request" ? (
                      <HttpStepIcon />
                    ) : node?.type === "ask_buttons" ? (
                      <Rows3 className="size-5 text-violet-600" />
                    ) : node?.type === "ask_question" ? (
                      <MessageSquareQuote className="size-5 text-violet-600" />
                    ) : node?.type === "send_media" ? (
                      <ImageIcon className="size-5 text-sky-700" />
                    ) : node?.type === "send_link_button" ? (
                      <RectangleEllipsis className="size-5 text-sky-700" />
                    ) : (
                      <MessageStepIcon />
                    )}
                  </span>
                )}
                <div className="flex-1">
                  <h2 className="font-semibold">
                    {node?.type === "http_request"
                      ? "Send HTTP request"
                      : node?.type === "send_message"
                        ? "Send message"
                        : node?.type === "end"
                          ? "End"
                          : node?.type === "send_media"
                            ? "Send media"
                            : node?.type === "send_link_button"
                              ? "Link button"
                              : node?.type === "ask_question"
                                ? "Ask a question"
                                : node?.type === "ask_buttons"
                                  ? "Ask with buttons"
                                  : "Someone messages you"}
                  </h2>
                  {[
                    "send_message",
                    "http_request",
                    "send_media",
                    "send_link_button",
                    "ask_question",
                    "ask_buttons",
                  ].includes(node?.type ?? "") && (
                    <p className="mt-1 text-sm text-muted-foreground">
                      {node?.type === "http_request"
                        ? "Calls another system"
                        : node?.type === "send_media"
                          ? "An image, video, audio or file"
                          : node?.type === "send_link_button"
                            ? "A message with one link button"
                            : node?.type === "ask_question"
                              ? "Waits for a typed answer and saves it"
                              : node?.type === "ask_buttons"
                                ? "Up to 3 reply buttons"
                                : "Text, with values like their name"}
                    </p>
                  )}
                </div>
                <Button
                  aria-label="Close step settings"
                  size="icon-sm"
                  variant="ghost"
                  onClick={() => setInspector(false)}
                >
                  <X className="size-4" />
                </Button>
              </div>
              {nodeIssues.length > 0 && (
                <div className="overflow-hidden rounded-xl border border-amber-300/70 bg-amber-50 text-amber-950 dark:bg-amber-950/25 dark:text-amber-100">
                  {nodeIssues.map((issue, index) => (
                    <div
                      key={index}
                      className="flex items-center gap-3 border-b border-amber-300/50 p-3 last:border-b-0"
                    >
                      <Info className="size-4 shrink-0 text-amber-600" />
                      <span className="flex-1 text-sm">{issue.message}</span>
                      {issue.message === "Write the message." && (
                        <Button
                          variant="outline"
                          size="sm"
                          onClick={() =>
                            document
                              .querySelector<HTMLTextAreaElement>(
                                '[aria-label="Message text"]',
                              )
                              ?.focus()
                          }
                        >
                          Write it
                        </Button>
                      )}
                    </div>
                  ))}
                </div>
              )}
              <fieldset disabled={disabled} className="space-y-4">
                {node?.type === "http_request" ? (
                  <HttpRequestSettings
                    key={`${node.key}:${flow.revision}`}
                    node={node}
                    nodes={flow.nodes}
                    flowId={flow.id}
                    revision={flow.revision}
                    disabled={disabled}
                    onChange={changeStep}
                    onDelete={() => {
                      const removed = new Set([node.key]);
                      change({
                        nodes: flow.nodes
                          .filter((n) => !removed.has(n.key))
                          .map((n) => disconnect(n, removed)),
                      });
                      setSelected(
                        flow.nodes.find((n) => n.type === "start")?.key ?? "",
                      );
                    }}
                  />
                ) : node?.type === "send_message" ? (
                  <>
                    <div className="space-y-2">
                      <div className="flex items-center justify-between">
                        <label
                          htmlFor="bot-message-text"
                          className="text-sm font-medium"
                        >
                          Message text
                        </label>
                        <VariablePicker
                          disabled={disabled}
                          label="Insert a value into message"
                          onInsert={(value) => {
                            const field = document.getElementById(
                              "bot-message-text",
                            ) as HTMLTextAreaElement | null;
                            const at =
                                field?.selectionStart ?? node.text.length,
                              end = field?.selectionEnd ?? at;
                            changeStep({
                              text:
                                node.text.slice(0, at) +
                                value +
                                node.text.slice(end),
                            });
                            requestAnimationFrame(() => {
                              field?.focus();
                              field?.setSelectionRange(
                                at + value.length,
                                at + value.length,
                              );
                            });
                          }}
                        />
                      </div>
                      <Textarea
                        id="bot-message-text"
                        className="min-h-36 resize-y"
                        aria-label="Message text"
                        value={node.text}
                        maxLength={4096}
                        rows={6}
                        onChange={(e) => changeStep({ text: e.target.value })}
                        placeholder="Write your message…"
                      />
                    </div>
                    <p className="text-xs text-muted-foreground">
                      {node.text.length}/4096 characters
                    </p>
                    <div className="flex items-center justify-between border-t border-border pt-4">
                      <span className="text-sm">Typing delay</span>
                      <div
                        className="flex items-center overflow-hidden rounded-lg border border-border text-sm text-muted-foreground"
                        title="Typing delay is coming in a later checkpoint"
                      >
                        <button
                          type="button"
                          disabled
                          aria-label="Decrease typing delay"
                          className="border-r border-border p-2"
                        >
                          <Minus className="size-3" />
                        </button>
                        <span className="px-5 py-2">Off</span>
                        <button
                          type="button"
                          disabled
                          aria-label="Increase typing delay"
                          className="border-l border-border p-2"
                        >
                          <Plus className="size-3" />
                        </button>
                      </div>
                    </div>
                    <p className="text-xs text-muted-foreground">
                      Typing indicators are not available yet.
                    </p>
                    <h3 className="border-t border-border pt-4 text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                      Next steps
                    </h3>
                    <label className="block space-y-2 text-sm font-medium">
                      Then
                      <select
                        aria-label="Then"
                        className="h-10 w-full rounded-md border border-input bg-background px-2 text-sm"
                        value={node.nextNodeKey}
                        onChange={(e) =>
                          changeStep({ nextNodeKey: e.target.value })
                        }
                      >
                        <option value="">+ Connect</option>
                        {flow.nodes
                          .filter(
                            (n) => n.key !== node.key && n.type !== "start",
                          )
                          .map((n) => (
                            <option key={n.key} value={n.key}>
                              {n.type === "end"
                                ? "End"
                                : n.text.slice(0, 24) || n.key}
                            </option>
                          ))}
                      </select>
                    </label>
                    <Button
                      variant="outline"
                      className="w-full text-destructive"
                      onClick={() => {
                        change({
                          nodes: flow.nodes
                            .filter((n) => n.key !== selected)
                            .map((n) => disconnect(n, new Set([selected]))),
                        });
                        setSelected(
                          flow.nodes.find((n) => n.type === "start")!.key,
                        );
                      }}
                    >
                      <Trash2 className="size-4" />
                      Delete step
                    </Button>
                  </>
                ) : node?.type === "send_media" ? (
                  <>
                    <MediaStepSettings
                      node={node}
                      disabled={disabled}
                      onChange={changeStep}
                      onUploading={setUploadBusy}
                    />
                    <h3 className="border-t border-border pt-4 text-xs font-semibold uppercase tracking-wide text-muted-foreground">
                      Next steps
                    </h3>
                    <label className="block space-y-2 text-sm">
                      Then
                      <select
                        aria-label="Then"
                        className="h-10 w-full rounded-md border border-input bg-background px-2"
                        value={node.nextNodeKey}
                        onChange={(e) =>
                          changeStep({ nextNodeKey: e.target.value })
                        }
                      >
                        <option value="">+ Connect</option>
                        {flow.nodes
                          .filter(
                            (n) => n.key !== node.key && n.type !== "start",
                          )
                          .map((n) => (
                            <option key={n.key} value={n.key}>
                              {n.type === "end"
                                ? "End"
                                : n.type === "send_media"
                                  ? "Send media"
                                  : n.text.slice(0, 24) || n.key}
                            </option>
                          ))}
                      </select>
                    </label>
                    <Button
                      variant="outline"
                      className="w-full text-destructive"
                      onClick={() => {
                        change({
                          nodes: flow.nodes
                            .filter((n) => n.key !== selected)
                            .map((n) => disconnect(n, new Set([selected]))),
                        });
                        setSelected(
                          flow.nodes.find((n) => n.type === "start")!.key,
                        );
                      }}
                    >
                      <Trash2 className="size-4" />
                      Delete step
                    </Button>
                  </>
                ) : node?.type === "ask_buttons" ? (
                  <ButtonsSettings
                    node={node}
                    nodes={flow.nodes}
                    disabled={disabled}
                    onChange={changeStep}
                    onUploading={setUploadBusy}
                    onDelete={() => {
                      change({
                        nodes: flow.nodes
                          .filter((n) => n.key !== node.key)
                          .map((n) => disconnect(n, new Set([node.key]))),
                      });
                      setSelected(
                        flow.nodes.find((n) => n.type === "start")?.key ?? "",
                      );
                    }}
                  />
                ) : node?.type === "ask_question" ? (
                  <>
                    <QuestionSettings
                      node={node}
                      disabled={disabled}
                      onChange={changeStep}
                    />
                    <ReplyStepActions
                      node={node}
                      nodes={flow.nodes}
                      disabled={disabled}
                      onConnect={(key) => changeStep({ nextNodeKey: key })}
                      onDelete={() => {
                        change({
                          nodes: flow.nodes
                            .filter((n) => n.key !== node.key)
                            .map((n) => disconnect(n, new Set([node.key]))),
                        });
                        setSelected(
                          flow.nodes.find((n) => n.type === "start")?.key ?? "",
                        );
                      }}
                    />
                  </>
                ) : node?.type === "send_link_button" ? (
                  <>
                    <LinkButtonSettings
                      node={node}
                      disabled={disabled}
                      onChange={changeStep}
                    />
                    <ReplyStepActions
                      node={node}
                      nodes={flow.nodes}
                      disabled={disabled}
                      onConnect={(key) => changeStep({ nextNodeKey: key })}
                      onDelete={() => {
                        change({
                          nodes: flow.nodes
                            .filter((n) => n.key !== selected)
                            .map((n) => disconnect(n, new Set([selected]))),
                        });
                        setSelected(
                          flow.nodes.find((n) => n.type === "start")!.key,
                        );
                      }}
                    />
                  </>
                ) : node?.type === "start" ? (
                  <>
                    <label className="block space-y-2 text-sm font-medium">
                      Start the bot when
                      <select
                        aria-label="Start the bot when"
                        className="h-10 w-full rounded-md border border-input bg-background px-2 text-sm"
                        value={flow.triggerType}
                        onChange={(e) =>
                          change({ triggerType: e.target.value as FlowTrigger })
                        }
                      >
                        <option value="keyword">
                          Their message has a keyword
                        </option>
                        <option value="first_inbound_message">
                          It is their first message
                        </option>
                        <option value="manual">Manual (cannot activate)</option>
                      </select>
                    </label>
                    {flow.triggerType === "keyword" && (
                      <>
                        <label className="block space-y-2 text-sm font-medium">
                          Keywords
                          <Input
                            aria-label="Keywords"
                            value={keywords}
                            maxLength={3029}
                            onChange={(e) => {
                              history.remember(
                                {
                                  ...flow,
                                  keywords: keywords
                                    .split(",")
                                    .map((k) => k.trim()),
                                },
                                "keywords",
                              );
                              setKeywords(e.target.value);
                              setDirty(true);
                              setNotice("");
                            }}
                            placeholder="hi, hello, order status"
                          />
                        </label>
                        <p className="text-xs text-muted-foreground">
                          Separate up to 30 keywords with commas.
                        </p>
                        <label className="block space-y-2 text-sm font-medium">
                          Match
                          <select
                            aria-label="Match"
                            className="h-10 w-full rounded-md border border-input bg-background px-2 text-sm"
                            value={flow.matchMode}
                            onChange={(e) =>
                              change({ matchMode: e.target.value as MatchMode })
                            }
                          >
                            <option value="has_word">Has word or phrase</option>
                            <option value="exact">Is exactly</option>
                            <option value="contains">Contains</option>
                          </select>
                        </label>
                      </>
                    )}
                    <label className="block space-y-2 text-sm font-medium">
                      First step
                      <select
                        aria-label="First step"
                        className="h-10 w-full rounded-md border border-input bg-background px-2 text-sm"
                        value={node.nextNodeKey}
                        onChange={(e) =>
                          changeStep({ nextNodeKey: e.target.value })
                        }
                      >
                        <option value="">Not connected</option>
                        {flow.nodes
                          .filter((n) => n.type !== "start")
                          .map((n) => (
                            <option key={n.key} value={n.key}>
                              {n.type === "end"
                                ? "End"
                                : n.text.slice(0, 24) || n.key}
                            </option>
                          ))}
                      </select>
                    </label>
                  </>
                ) : (
                  <p className="text-sm text-muted-foreground">
                    This step ends the conversation.
                  </p>
                )}
                <div className="space-y-4 border-t border-border pt-4">
                  <h3 className="text-sm font-semibold">Bot settings</h3>
                  <label className="block space-y-2 text-sm font-medium">
                    Bot name
                    <Input
                      aria-label="Bot name"
                      value={flow.name}
                      maxLength={100}
                      onChange={(e) => change({ name: e.target.value })}
                    />
                  </label>
                  <label className="block space-y-2 text-sm font-medium">
                    Description
                    <Textarea
                      aria-label="Description"
                      value={flow.description ?? ""}
                      maxLength={1000}
                      onChange={(e) => change({ description: e.target.value })}
                    />
                  </label>
                  <fieldset className="space-y-2">
                    <legend className="mb-2 text-sm font-medium">
                      Runs on
                    </legend>
                    {channels
                      .filter((c) => c.channelType === "whatsapp")
                      .map((c) => (
                        <label
                          key={c.id}
                          className="flex items-start gap-2 text-sm"
                        >
                          <input
                            type="checkbox"
                            className="mt-1"
                            checked={flow.channelIds.includes(c.id)}
                            onChange={(e) =>
                              change({
                                channelIds: e.target.checked
                                  ? [...flow.channelIds, c.id]
                                  : flow.channelIds.filter((id) => id !== c.id),
                              })
                            }
                          />
                          <span className="break-words">
                            {c.name}
                            <span className="block text-xs text-muted-foreground">
                              {c.displayAddress}
                              {!c.enabled ? " · Disconnected" : ""}
                            </span>
                          </span>
                        </label>
                      ))}
                    {channels.length === 0 && (
                      <Link
                        href="/settings?tab=channels"
                        className="text-sm text-primary underline"
                      >
                        Connect a WhatsApp number
                      </Link>
                    )}
                  </fieldset>
                </div>
              </fieldset>
            </aside>
          )}
        </div>
      </section>
    </FlowVariablesContext.Provider>
  );
}
