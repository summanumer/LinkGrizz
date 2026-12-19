"use client";
import { useMemo, useState, useRef } from "react";
import {
  ReactFlow,
  ReactFlowProvider,
  Background,
  Controls,
  MiniMap,
  Handle,
  Position,
  useReactFlow,
  type Node,
  type NodeProps,
  type Connection,
  type NodeChange,
} from "@xyflow/react";
import "@xyflow/react/dist/style.css";
import {
  MessageSquare,
  Play,
  Flag,
  Maximize,
  ImageIcon,
  RectangleEllipsis,
  ExternalLink,
  MessageSquareQuote,
  Rows3,
} from "lucide-react";
import { HttpStepIcon } from "./http-request-settings";
import { emptyHttpConfig } from "@/lib/api/flows";
import { disconnect } from "./graph-paths";
import { Button } from "@/components/ui/button";
import { MessageStepIcon, futureSteps } from "./bot-editor-tools";
import type { BotNode } from "@/lib/api/flows";

type Step = Node<
  { step: BotNode; keywords: string; channelName: string },
  "botStep"
>;
function StepCard({ data, selected }: NodeProps<Step>) {
  const n = data.step;
  const Icon =
    n.type === "start"
      ? Play
      : n.type === "end"
        ? Flag
        : n.type === "send_media"
          ? ImageIcon
          : n.type === "send_link_button"
            ? RectangleEllipsis
            : n.type === "ask_question"
              ? MessageSquareQuote
              : n.type === "ask_buttons"
                ? Rows3
                : MessageSquare;
  return (
    <div
      className={`w-[320px] overflow-visible rounded-xl border bg-card text-foreground shadow-sm ${selected ? "border-primary ring-2 ring-primary/15" : "border-border"}`}
    >
      <div className="flex items-center gap-3 border-b border-border px-4 py-4">
        <span
          className={`flex size-8 items-center justify-center rounded-lg ${n.type === "start" ? "bg-amber-100 text-amber-700" : "bg-blue-100 text-blue-600"}`}
        >
          {n.type === "http_request" ? (
            <HttpStepIcon className="size-4" />
          ) : n.type === "send_message" ? (
            <MessageStepIcon className="size-4" />
          ) : (
            <Icon className="size-4" />
          )}
        </span>
        <strong className="text-sm">
          {n.type === "http_request"
            ? "Send HTTP request"
            : n.type === "start"
              ? "Someone messages you"
              : n.type === "end"
                ? "End"
                : n.type === "send_media"
                  ? "Send media"
                  : n.type === "send_link_button"
                    ? "Link button"
                    : n.type === "ask_question"
                      ? "Ask a question"
                      : n.type === "ask_buttons"
                        ? "Ask with buttons"
                        : "Send message"}
        </strong>
      </div>
      <div className="p-4">
        <div className="mb-3 flex items-center gap-2 text-xs text-muted-foreground">
          <MessageSquare className="size-3 text-emerald-600" />
          {data.channelName || "WhatsApp conversation"}
        </div>
        <div className="rounded-lg bg-muted/60 p-4">
          {n.type === "ask_buttons" && n.buttons?.header && (
            <div className="mb-3 rounded-md border border-dashed border-violet-300 p-3 text-xs text-violet-700">
              {n.buttons.header.type}:{" "}
              {n.buttons.header.filename ||
                n.buttons.header.url ||
                "Header media"}
            </div>
          )}
          <p className="whitespace-pre-wrap break-words text-sm leading-relaxed">
            {n.type === "http_request"
              ? `${n.httpRequest?.method ?? "POST"} ${n.httpRequest?.url?.split("?")[0] || "Add an address"}`
              : n.type === "start"
                ? "When their message matches:"
                : n.type === "end"
                  ? "Finish this conversation"
                  : n.type === "send_media"
                    ? `${n.media?.type ?? "image"}: ${n.media?.filename || n.media?.url || "Choose a file or media URL"}`
                    : n.text.slice(0, 160) || "Click to enter a message"}
          </p>
          {n.type === "ask_buttons" && (
            <div className="mt-3 space-y-2">
              <p className="break-words text-xs text-muted-foreground">
                {n.buttons?.footer}
              </p>
              {n.buttons?.choices.map((b) => (
                <div
                  key={b.id}
                  className="relative rounded-lg border bg-card px-3 py-2 text-center text-sm text-sky-700"
                >
                  ↩ {b.label || "Button"}
                  <Handle
                    type="source"
                    position={Position.Right}
                    id={"button:" + b.id}
                    aria-label={"Connect button " + b.label + " from " + n.key}
                    className="!size-4 !border-2 !border-background !bg-violet-500"
                  />
                </div>
              ))}
            </div>
          )}
          {n.type === "ask_question" && (
            <div className="mt-3 space-y-2 text-xs text-violet-700">
              <div className="rounded-md border border-dashed border-violet-300 p-2 text-right">
                Their answer
              </div>
              <p>
                Saves as <strong>{n.question?.variable || "answer"}</strong>
              </p>
              {n.question?.expected === "choice" &&
                n.question.options.map((o, i) => (
                  <div
                    key={i}
                    className="rounded border bg-card p-2 text-center"
                  >
                    {o}
                  </div>
                ))}
            </div>
          )}
          {n.type === "send_link_button" && (
            <>
              <p className="mt-2 break-words text-xs text-muted-foreground">
                {n.linkButton?.footer}
              </p>
              <div className="mt-3 flex items-center justify-center gap-2 rounded-md border border-sky-200 bg-card px-3 py-2 text-sm text-sky-700">
                <ExternalLink className="size-4" />
                {n.linkButton?.buttonText || "Open link"}
              </div>
            </>
          )}
          {n.type === "start" && (
            <div className="mt-3 flex flex-wrap gap-1">
              {(data.keywords || "Choose a trigger")
                .split(",")
                .map((word, index) => (
                  <span
                    key={index}
                    className="rounded-md border border-border bg-card px-2 py-1 text-xs"
                  >
                    {word.trim()}
                  </span>
                ))}
            </div>
          )}
        </div>
      </div>
      {n.type !== "end" && n.type !== "http_request" && (
        <div className="border-t border-border px-4 py-3 text-right text-xs text-muted-foreground">
          {n.type === "ask_buttons"
            ? "No match / other →"
            : n.type === "ask_question"
              ? "Answered →"
              : "Then →"}
        </div>
      )}
      {n.type === "http_request" && (
        <div className="border-t">
          {(["success", "failure"] as const).map((branch) => (
            <div
              className={`relative px-4 py-3 text-xs ${branch === "success" ? "text-emerald-700" : "text-red-600"}`}
              key={branch}
            >
              {branch === "success" ? "Success" : "Failure"}
              <Handle
                type="source"
                position={Position.Right}
                id={branch}
                aria-label={`Connect ${branch} from ${n.key}`}
                className={`!size-4 !border-2 !border-background ${branch === "success" ? "!bg-emerald-500" : "!bg-red-500"}`}
              />
            </div>
          ))}
        </div>
      )}
      {n.type !== "start" && (
        <Handle
          type="target"
          position={Position.Left}
          aria-label={`Connect to ${n.key}`}
          className="!size-4 !border-2 !border-background !bg-primary"
        />
      )}
      {n.type !== "end" && n.type !== "http_request" && (
        <Handle
          type="source"
          id={n.type === "ask_buttons" ? "other" : undefined}
          position={Position.Right}
          aria-label={`Connect from ${n.key}`}
          className="!size-4 !border-2 !border-background !bg-primary"
        />
      )}
    </div>
  );
}
const types = { botStep: StepCard };
interface Props {
  nodes: BotNode[];
  selected: string;
  keywords: string;
  channelName: string;
  disabled: boolean;
  onSelect: (key: string) => void;
  onChange: (nodes: BotNode[], group?: string) => void;
}
function Canvas({
  nodes,
  selected,
  keywords,
  channelName,
  disabled,
  onSelect,
  onChange,
}: Props) {
  const { screenToFlowPosition, fitView } = useReactFlow();
  const moveSession = useRef(0);
  const [dimensions, setDimensions] = useState<
    Record<string, { width: number; height: number }>
  >({});
  const visual = useMemo<Step[]>(
    () =>
      nodes.map((n) => ({
        id: n.key,
        type: "botStep",
        position: { x: n.x, y: n.y },
        measured: dimensions[n.key],
        data: { step: n, keywords, channelName },
        selected: n.key === selected,
        deletable: [
          "http_request",
          "send_message",
          "send_media",
          "send_link_button",
          "ask_question",
          "ask_buttons",
        ].includes(n.type),
      })),
    [nodes, selected, keywords, channelName, dimensions],
  );
  const edges = useMemo(
    () =>
      nodes.flatMap((n) => [
        ...(n.type === "http_request"
          ? (["success", "failure"] as const)
              .filter((b) => n.httpRequest?.[`${b}NodeKey`])
              .map((b) => ({
                id: n.key + ":" + b,
                source: n.key,
                target: n.httpRequest![`${b}NodeKey`],
                sourceHandle: b,
                label: b === "success" ? "Success" : "Failure",
                type: "smoothstep",
                style: {
                  stroke: b === "success" ? "#059669" : "#dc2626",
                  strokeWidth: 2,
                },
              }))
          : []),
        ...(n.nextNodeKey && n.type !== "http_request"
          ? [
              {
                id: `${n.key}->${n.nextNodeKey}`,
                source: n.key,
                target: n.nextNodeKey,
                sourceHandle: n.type === "ask_buttons" ? "other" : undefined,
                type: "smoothstep",
                style: { stroke: "var(--primary)", strokeWidth: 2 },
              },
            ]
          : []),
        ...(n.type === "ask_buttons"
          ? (n.buttons?.choices
              .filter((b) => b.nextNodeKey)
              .map((b) => ({
                id: n.key + ":" + b.id,
                source: n.key,
                target: b.nextNodeKey,
                sourceHandle: "button:" + b.id,
                label: b.label,
                type: "smoothstep",
                style: { stroke: "#7c3aed", strokeWidth: 2 },
              })) ?? [])
          : []),
      ]),
    [nodes],
  );
  function add(
    position?: { x: number; y: number },
    type:
      | "http_request"
      | "send_message"
      | "send_media"
      | "send_link_button"
      | "ask_question"
      | "ask_buttons" = "send_message",
  ) {
    if (disabled || nodes.length >= 52) return;
    const key = `message_${crypto.randomUUID().slice(0, 8)}`;
    const p = position ?? { x: 350 + (nodes.length - 2) * 60, y: 300 };
    onChange([
      ...nodes,
      {
        key,
        type,
        ...(type === "http_request" ? { httpRequest: emptyHttpConfig() } : {}),
        ...(type === "send_media"
          ? {
              media: {
                type: "image" as const,
                url: "",
                assetId: null,
                caption: "",
                filename: "",
              },
            }
          : {}),
        ...(type === "ask_buttons"
          ? {
              buttons: {
                choices: [
                  { id: "option_1", label: "Option 1", nextNodeKey: "" },
                ],
                footer: "",
                carryOn: false,
                header: null,
              },
            }
          : {}),
        ...(type === "ask_question"
          ? {
              question: {
                expected: "text",
                variable: "answer",
                options: [],
                customField: "",
                allowSkip: false,
                invalidReply: "Please enter a valid answer.",
              },
            }
          : {}),
        ...(type === "send_link_button"
          ? { linkButton: { buttonText: "Open link", url: "", footer: "" } }
          : {}),
        text: "",
        nextNodeKey: "",
        x: Math.round(p.x),
        y: Math.round(p.y),
      },
    ]);
    onSelect(key);
  }
  function connect(c: Connection) {
    if (
      disabled ||
      !c.source ||
      !c.target ||
      c.source === c.target ||
      nodes.find((n) => n.key === c.target)?.type === "start" ||
      nodes.find((n) => n.key === c.source)?.type === "end"
    )
      return;
    onChange(
      nodes.map((n) =>
        n.key === c.source
          ? n.type === "http_request" &&
            n.httpRequest &&
            (c.sourceHandle === "success" || c.sourceHandle === "failure")
            ? {
                ...n,
                nextNodeKey: "",
                httpRequest: {
                  ...n.httpRequest,
                  [`${c.sourceHandle}NodeKey`]: c.target!,
                },
              }
            : n.type === "ask_buttons" &&
                c.sourceHandle?.startsWith("button:") &&
                n.buttons
              ? {
                  ...n,
                  buttons: {
                    ...n.buttons,
                    choices: n.buttons.choices.map((b) =>
                      b.id === c.sourceHandle!.slice(7)
                        ? { ...b, nextNodeKey: c.target! }
                        : b,
                    ),
                  },
                }
              : { ...n, nextNodeKey: c.target! }
          : n,
      ),
    );
  }
  function changes(items: NodeChange<Step>[]) {
    const sizes = items.filter(
      (c): c is Extract<NodeChange<Step>, { type: "dimensions" }> =>
        c.type === "dimensions" && !!c.dimensions,
    );
    if (sizes.length)
      setDimensions((current) => {
        const next = { ...current };
        for (const size of sizes)
          if (size.dimensions) next[size.id] = size.dimensions;
        return next;
      });
    if (disabled) return;
    const moves = items.filter(
      (c): c is Extract<NodeChange<Step>, { type: "position" }> =>
        c.type === "position" && !!c.position,
    );
    if (moves.length)
      onChange(
        nodes.map((n) => {
          const c = moves.find((c) => c.id === n.key);
          return c?.position
            ? { ...n, x: Math.round(c.position.x), y: Math.round(c.position.y) }
            : n;
        }),
        `move:${moveSession.current}`,
      );
    if (moves.some((c) => c.dragging === false)) moveSession.current++;
  }
  return (
    <div className="relative flex min-h-[520px] min-w-0 bg-[#f8faf8] dark:bg-background lg:min-h-0">
      <div
        aria-label="Step palette"
        className="z-10 flex max-h-[520px] w-16 shrink-0 flex-col items-center gap-3 overflow-y-auto lg:max-h-none border-r border-border bg-card py-4"
      >
        <span className="text-[10px] font-semibold uppercase tracking-wider text-muted-foreground">
          Steps
        </span>
        <Button
          type="button"
          aria-label="Send message"
          title="Send message — click or drag onto the canvas"
          size="icon"
          variant="outline"
          className="size-11 border-blue-200 bg-blue-50 text-blue-600 hover:bg-blue-100"
          disabled={disabled || nodes.length >= 52}
          draggable={!disabled}
          onDragStart={(e) => {
            e.dataTransfer.setData("application/bot-step", "send_message");
            e.dataTransfer.effectAllowed = "move";
          }}
          onClick={() => add()}
        >
          <MessageStepIcon />
        </Button>
        <Button
          type="button"
          aria-label="Send media"
          title="Send media — image, video, audio or file"
          size="icon"
          variant="outline"
          className="size-10 shrink-0 text-sky-700"
          disabled={disabled || nodes.length >= 52}
          draggable={!disabled}
          onDragStart={(e) => {
            e.dataTransfer.setData("application/bot-step", "send_media");
            e.dataTransfer.effectAllowed = "move";
          }}
          onClick={() => add(undefined, "send_media")}
        >
          <ImageIcon className="size-5" />
        </Button>
        <Button
          type="button"
          aria-label="Link button"
          title="Link button — a message with one link button"
          size="icon"
          variant="outline"
          className="size-10 shrink-0 text-sky-700"
          disabled={disabled || nodes.length >= 52}
          draggable={!disabled}
          onDragStart={(e) => {
            e.dataTransfer.setData("application/bot-step", "send_link_button");
            e.dataTransfer.effectAllowed = "move";
          }}
          onClick={() => add(undefined, "send_link_button")}
        >
          <RectangleEllipsis className="size-5" />
        </Button>
        <button
          type="button"
          aria-label="Ask a question"
          title="Ask a question — wait for their answer"
          className="flex size-11 items-center justify-center rounded-lg border border-violet-200 bg-card text-violet-600 hover:bg-violet-50 disabled:opacity-40"
          disabled={disabled || nodes.length >= 52}
          draggable={!disabled}
          onDragStart={(e) =>
            e.dataTransfer.setData("application/bot-step", "ask_question")
          }
          onClick={() => add(undefined, "ask_question")}
        >
          <MessageSquareQuote className="size-5" />
        </button>
        <button
          type="button"
          aria-label="Ask with buttons"
          title="Ask with buttons — up to 3 reply buttons"
          className="flex size-11 items-center justify-center rounded-lg border border-violet-200 bg-card text-violet-600 hover:bg-violet-50 disabled:opacity-40"
          disabled={disabled || nodes.length >= 52}
          draggable={!disabled}
          onDragStart={(e) =>
            e.dataTransfer.setData("application/bot-step", "ask_buttons")
          }
          onClick={() => add(undefined, "ask_buttons")}
        >
          <Rows3 className="size-5" />
        </button>
        <Button
          type="button"
          aria-label="Send HTTP request"
          title="Send HTTP request - Calls another system"
          size="icon"
          variant="outline"
          className="size-11 shrink-0 border-pink-200 bg-pink-50 text-pink-600 hover:bg-pink-100"
          disabled={disabled || nodes.length >= 52}
          draggable={!disabled}
          onDragStart={(e) => {
            e.dataTransfer.setData("application/bot-step", "http_request");
            e.dataTransfer.effectAllowed = "move";
          }}
          onClick={() => add(undefined, "http_request")}
        >
          <HttpStepIcon />
        </Button>
        {futureSteps.map((step, index) => {
          const Icon = step.icon;
          return (
            <div
              key={step.label}
              className={`shrink-0 ${index === 0 || index === 9 ? "mt-1 border-t border-border pt-3" : ""}`}
              title={`${step.label} — coming soon`}
            >
              <button
                type="button"
                disabled
                aria-label={`${step.label} (coming soon)`}
                className={`flex size-10 items-center justify-center rounded-lg border border-border bg-card ${step.group === 0 ? "text-sky-700 dark:text-sky-400" : step.group === 2 ? "text-amber-700 dark:text-amber-400" : "text-violet-600 dark:text-violet-400"}`}
              >
                <Icon className="size-5" strokeWidth={1.8} />
              </button>
            </div>
          );
        })}
        <div className="mt-auto shrink-0">
          <Button
            type="button"
            aria-label="Fit view"
            title="Fit view"
            size="icon"
            variant="ghost"
            onClick={() => fitView({ padding: 0.18 })}
          >
            <Maximize className="size-4" />
          </Button>
        </div>
      </div>
      <div
        className="relative min-h-[520px] min-w-0 flex-1 lg:min-h-0"
        aria-label="Bot canvas"
        onDragOver={(e) => {
          e.preventDefault();
          e.dataTransfer.dropEffect = "move";
        }}
        onDrop={(e) => {
          e.preventDefault();
          const type = e.dataTransfer.getData("application/bot-step");
          if (
            type === "http_request" ||
            type === "ask_buttons" ||
            type === "send_message" ||
            type === "send_media" ||
            type === "send_link_button" ||
            type === "ask_question"
          )
            add(screenToFlowPosition({ x: e.clientX, y: e.clientY }), type);
        }}
      >
        <ReactFlow<Step>
          nodes={visual}
          edges={edges}
          nodeTypes={types}
          onNodesChange={changes}
          onConnect={connect}
          onNodeClick={(_, n) => onSelect(n.id)}
          onNodesDelete={(removed) => {
            if (disabled) return;
            const ids = new Set(
              removed
                .filter((n) =>
                  [
                    "http_request",
                    "send_message",
                    "send_media",
                    "send_link_button",
                    "ask_question",
                    "ask_buttons",
                  ].includes(n.data.step.type),
                )
                .map((n) => n.id),
            );
            onChange(
              nodes
                .filter((n) => !ids.has(n.key))
                .map((n) => disconnect(n, ids)),
            );
          }}
          onEdgesDelete={(removed) => {
            if (!disabled)
              onChange(
                nodes.map((n) => ({
                  ...n,
                  ...(n.httpRequest
                    ? {
                        httpRequest: {
                          ...n.httpRequest,
                          successNodeKey: removed.some(
                            (e) =>
                              e.source === n.key &&
                              e.sourceHandle === "success",
                          )
                            ? ""
                            : n.httpRequest.successNodeKey,
                          failureNodeKey: removed.some(
                            (e) =>
                              e.source === n.key &&
                              e.sourceHandle === "failure",
                          )
                            ? ""
                            : n.httpRequest.failureNodeKey,
                        },
                      }
                    : {}),
                  nextNodeKey: removed.some(
                    (e) =>
                      e.source === n.key &&
                      (!e.sourceHandle || e.sourceHandle === "other"),
                  )
                    ? ""
                    : n.nextNodeKey,
                  ...(n.buttons
                    ? {
                        buttons: {
                          ...n.buttons,
                          choices: n.buttons.choices.map((b) => ({
                            ...b,
                            nextNodeKey: removed.some(
                              (e) =>
                                e.source === n.key &&
                                e.sourceHandle === "button:" + b.id,
                            )
                              ? ""
                              : b.nextNodeKey,
                          })),
                        },
                      }
                    : {}),
                })),
              );
          }}
          nodesDraggable={!disabled}
          nodesConnectable={!disabled}
          elementsSelectable
          fitView
          fitViewOptions={{ padding: 0.2 }}
          minZoom={0.1}
          maxZoom={1.4}
          deleteKeyCode={disabled ? null : ["Backspace", "Delete"]}
        >
          <Background gap={20} size={1} />
          <Controls showInteractive={false} />
          <MiniMap
            pannable
            zoomable
            nodeColor="var(--primary)"
            className="!h-20 !w-28"
          />
        </ReactFlow>
      </div>
    </div>
  );
}
export function BotCanvas(props: Props) {
  return (
    <ReactFlowProvider>
      <Canvas {...props} />
    </ReactFlowProvider>
  );
}
