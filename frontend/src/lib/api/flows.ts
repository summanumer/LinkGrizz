"use client";
import { apiResult } from "./client";
import { apiMutation } from "./mutation";
export type FlowTrigger = "manual" | "keyword" | "first_inbound_message";
export type MatchMode = "has_word" | "exact" | "contains";
export interface BotMedia {
  type: import("./media").MediaType;
  url?: string | null;
  assetId?: string | null;
  caption?: string | null;
  filename?: string | null;
}
export interface BotChoice {
  id: string;
  label: string;
  nextNodeKey: string;
}
export interface BotButtons {
  choices: BotChoice[];
  footer?: string | null;
  carryOn: boolean;
  header?: BotMedia | null;
}
export interface BotQuestion {
  expected: "text" | "email" | "phone" | "number" | "choice";
  variable: string;
  options: string[];
  customField?: string | null;
  allowSkip: boolean;
  invalidReply: string;
}
export interface BotLinkButton {
  buttonText: string;
  url?: string | null;
  footer?: string | null;
}
export interface HttpConfig {
  method: "GET" | "POST" | "PUT" | "PATCH" | "DELETE" | "HEAD" | "OPTIONS";
  url: string;
  headers: { name: string; value: string }[];
  bodyType: "contact" | "custom";
  body: string;
  retry: boolean;
  mappings: { path: string; target: "variable" | "custom"; name: string }[];
  successNodeKey: string;
  failureNodeKey: string;
}
export const emptyHttpConfig = (): HttpConfig => ({
  method: "POST",
  url: "",
  headers: [],
  bodyType: "contact",
  body: "{}",
  retry: false,
  mappings: [],
  successNodeKey: "",
  failureNodeKey: "",
});
export interface BotNode {
  httpRequest?: HttpConfig | null;
  buttons?: BotButtons | null;
  question?: BotQuestion | null;
  linkButton?: BotLinkButton | null;
  media?: BotMedia | null;
  key: string;
  type:
    | "start"
    | "send_message"
    | "send_media"
    | "ask_buttons"
    | "ask_question"
    | "http_request"
    | "send_link_button"
    | "end";
  text: string;
  nextNodeKey: string;
  x: number;
  y: number;
}
export interface FlowSummary {
  id: string;
  name: string;
  description: string | null;
  status: "draft" | "active" | "archived";
  triggerType: FlowTrigger;
  revision: number;
  updatedAt: string;
  channelIds: string[];
  stepCount: number;
  lastDeliveryStatus: string | null;
  lastDeliveryError: string | null;
}
export interface FlowDraft extends Omit<
  FlowSummary,
  "stepCount" | "lastDeliveryStatus" | "lastDeliveryError"
> {
  keywords: string[];
  messages: string[];
  nodes: BotNode[];
  matchMode: MatchMode;
}
export interface FlowListing {
  flows: FlowSummary[];
  canManage: boolean;
  hasMore: boolean;
}
export const FLOWS_API = "/api/workspace/flows";
export const loadFlows = () => apiResult<FlowListing>(FLOWS_API);
export const loadFlow = (id: string) =>
  apiResult<FlowDraft>(`${FLOWS_API}/${encodeURIComponent(id)}`);
export const createFlow = (name: string, channelIds: string[]) =>
  apiMutation<FlowDraft>(FLOWS_API, "POST", { name, channelIds });
export const saveFlow = (flow: FlowDraft) =>
  apiMutation<FlowDraft>(`${FLOWS_API}/${encodeURIComponent(flow.id)}`, "PUT", {
    name: flow.name,
    description: flow.description,
    triggerType: flow.triggerType,
    keywords: flow.keywords,
    matchMode: flow.matchMode,
    channelIds: flow.channelIds,
    nodes: flow.nodes,
    expectedRevision: flow.revision,
  });
export const setBotActive = (id: string, revision: number, active: boolean) =>
  apiMutation<FlowDraft>(
    `${FLOWS_API}/${encodeURIComponent(id)}/${active ? "activate" : "pause"}`,
    "POST",
    { expectedRevision: revision },
  );
