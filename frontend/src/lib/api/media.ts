"use client";
import { apiResult } from "./client";
export type MediaType = "image" | "video" | "audio" | "document";
export interface MediaAsset {
  id: string;
  filename: string;
  mediaType: MediaType;
  mimeType: string;
  byteSize: number;
  createdAt: string;
}
export const loadMedia = (type: MediaType, cursor = "") =>
  apiResult<{ assets: MediaAsset[]; nextCursor: string | null }>(
    `/api/workspace/media?type=${type}&cursor=${encodeURIComponent(cursor)}`,
  );
export async function uploadMedia(file: File, type: MediaType) {
  const csrf = await apiResult<{ token: string; headerName: string }>(
    "/api/auth/csrf",
  );
  if (csrf.error) return { data: null, error: csrf.error };
  if (
    !csrf.data?.token ||
    !["X-XSRF-TOKEN", "X-CSRF-TOKEN"].includes(csrf.data.headerName)
  )
    return {
      data: null,
      error: { status: 502, message: "Unable to prepare upload." },
    };
  const body = new FormData();
  body.append("file", file);
  return apiResult<MediaAsset>(`/api/workspace/media?type=${type}`, {
    method: "POST",
    headers: { [csrf.data.headerName]: csrf.data.token },
    body,
  });
}
export const mediaLimits: Record<MediaType, string> = {
  image: "JPEG, PNG or static WebP · up to 5 MB",
  video: "MP4 or 3GP · H.264/AAC · up to 16 MB",
  audio: "MP3, M4A, AAC, AMR or OGG/Opus · up to 16 MB",
  document: "PDF, text, Word, Excel or PowerPoint · up to 100 MB",
};
export const mediaAccept: Record<MediaType, string> = {
  image: ".jpg,.jpeg,.png,.webp",
  video: ".mp4,.3gp",
  audio: ".mp3,.m4a,.aac,.amr,.ogg",
  document: ".pdf,.txt,.doc,.docx,.xls,.xlsx,.ppt,.pptx",
};
