"use client";

import { apiResult } from "./client";

export interface Channel {
  id: string;
  channelType: string;
  name: string;
  enabled: boolean;
  displayAddress: string | null;
  connectionStatus: "unknown" | "valid" | "invalid";
  lastCheckedAt: string | null;
  lastError: string | null;
  revision: number;
  phoneNumberId: string | null;
  wabaId: string | null;
  registeredAt: string | null;
  subscribedAt: string | null;
  providerDisplayName: string | null;
}
export interface ChannelList {
  channels: Channel[];
  canManage: boolean;
  providerConfigured: boolean;
  graphVersion: string;
  embeddedSignupEnabled: false;
  webhookSupported: boolean;
}
export const CHANNELS_API = "/api/workspace/channels";
export const loadChannels = () => apiResult<ChannelList>(CHANNELS_API);

export async function channelMutation<T = Channel>(path: string, method: "POST" | "PATCH" | "PUT", body: unknown) {
  const csrf = await apiResult<{ token: string; headerName: string }>("/api/auth/csrf");
  if (csrf.error) return { data: null, error: csrf.error };
  if (!csrf.data?.token || !["X-XSRF-TOKEN", "X-CSRF-TOKEN"].includes(csrf.data.headerName))
    return { data: null, error: { status: 502, message: "Unable to prepare this request. Reload and try again." } };
  return apiResult<T>(path, {
    method,
    headers: { [csrf.data.headerName]: csrf.data.token },
    body: JSON.stringify(body),
  });
}

export interface MetaAppConfig {
  configured: boolean; encryptionReady: boolean; appId: string | null; revision: number;
  integrationId: string | null; publicBaseUrl: string | null; callbackUrl: string | null;
  verifyToken: string | null; verifiedAt: string | null; lastEventAt: string | null;
}
