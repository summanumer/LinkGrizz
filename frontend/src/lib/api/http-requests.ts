"use client";
import { apiResult } from "./client";
import { apiMutation } from "./mutation";
import type { HttpConfig } from "./flows";
export interface HttpCall {
  id: string;
  nodeKey: string;
  status:
    "pending" | "sending" | "success" | "failure" | "uncertain" | "cancelled";
  method: string;
  address: string;
  test: boolean;
  attempts: number;
  durationMs: number | null;
  httpStatus: number | null;
  error: string | null;
  createdAt: string;
  mappings: {
    path: string;
    target: string;
    name: string;
    status?: "saved" | "preview" | "not_saved";
    error?: string | null;
  }[];
  preview?: Record<string, unknown>;
  attemptResults?: {
    attempt: number;
    httpStatus: number | null;
    durationMs: number | null;
    error: string | null;
    responseBytes: number | null;
    contentType: string | null;
  }[];
}
export interface SigningMetadata {
  canManage: boolean;
  hasSecret: boolean;
  previousUntil: string | null;
}
export interface HttpContact {
  id: string;
  fullName: string;
  phone: string;
}
const base = (flow: string) =>
  `/api/workspace/flows/${encodeURIComponent(flow)}/http`;
export const testHttp = (
  flow: string,
  nodeKey: string,
  expectedRevision: number,
  config: HttpConfig,
  contactId: string,
  variables: Record<string, string>,
) =>
  apiMutation<HttpCall>(`${base(flow)}/test`, "POST", {
    nodeKey,
    expectedRevision,
    config,
    ...(contactId ? { contactId } : {}),
    variables,
  });
export const loadHttpCalls = (flow: string, nodeKey: string, cursor = "") =>
  apiResult<{ calls: HttpCall[]; nextCursor: string | null }>(
    `${base(flow)}/calls?nodeKey=${encodeURIComponent(nodeKey)}&cursor=${encodeURIComponent(cursor)}`,
  );
export const loadHttpCall = (flow: string, id: string) =>
  apiResult<HttpCall>(`${base(flow)}/calls/${encodeURIComponent(id)}`);
export const revealHttp = (
  flow: string,
  nodeKey: string,
  expectedRevision: number,
) =>
  apiMutation<{ config: HttpConfig }>(`${base(flow)}/reveal`, "POST", {
    nodeKey,
    expectedRevision,
  });
export const loadSigning = () =>
  apiResult<SigningMetadata>("/api/workspace/http-signing");
export const revealSigning = () =>
  apiMutation<{ secret: string }>(
    "/api/workspace/http-signing/reveal",
    "POST",
    {},
  );
export const rotateSigning = () =>
  apiMutation<SigningMetadata>(
    "/api/workspace/http-signing/rotate",
    "POST",
    {},
  );
export const loadHttpContacts = (q = "", cursor = "") =>
  apiResult<{ contacts: HttpContact[]; nextCursor: string | null }>(
    `/api/workspace/http-contacts?q=${encodeURIComponent(q)}&cursor=${encodeURIComponent(cursor)}`,
  );
