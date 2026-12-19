"use client";
import { useEffect, useRef, useState } from "react";
import {
  Upload,
  Images,
  FileImage,
  FileVideo,
  FileAudio,
  FileText,
  X,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import {
  Dialog,
  DialogContent,
  DialogTitle,
  DialogDescription,
} from "@/components/ui/dialog";
import {
  loadMedia,
  uploadMedia,
  mediaAccept,
  mediaLimits,
  type MediaAsset,
  type MediaType,
} from "@/lib/api/media";
import type { BotNode, BotMedia } from "@/lib/api/flows";
import { VariablePicker } from "./variable-picker";

export function MediaStepSettings({
  node,
  disabled,
  onChange,
  onUploading,
  headerOnly = false,
}: {
  node: BotNode;
  disabled: boolean;
  onChange: (patch: Partial<BotNode>) => void;
  onUploading: (busy: boolean) => void;
  headerOnly?: boolean;
}) {
  const media: BotMedia = node.media ?? {
    type: "image",
    url: "",
    assetId: null,
    caption: "",
    filename: "",
  };
  const [nextCursor, setNextCursor] = useState<string | null>(null),
    [moreBusy, setMoreBusy] = useState(false);
  const [gallery, setGallery] = useState(false),
    [assets, setAssets] = useState<MediaAsset[]>([]),
    [error, setError] = useState(""),
    [uploading, setUploading] = useState(false);
  const file = useRef<HTMLInputElement>(null),
    url = useRef<HTMLInputElement>(null),
    caption = useRef<HTMLTextAreaElement>(null);
  const Icons = {
    image: FileImage,
    video: FileVideo,
    audio: FileAudio,
    document: FileText,
  };
  const Icon = Icons[media.type];
  useEffect(() => {
    if (!gallery) return;
    let cancelled = false;
    loadMedia(media.type).then((result) => {
      if (cancelled) return;
      setError(result.error?.message ?? "");
      setAssets(result.data?.assets ?? []);
      setNextCursor(result.data?.nextCursor ?? null);
    });
    return () => {
      cancelled = true;
    };
  }, [gallery, media.type]);
  async function loadMore() {
    if (!nextCursor) return;
    setMoreBusy(true);
    const result = await loadMedia(media.type, nextCursor);
    if (result.error) setError(result.error.message);
    else {
      setAssets((current) => [...current, ...result.data!.assets]);
      setNextCursor(result.data!.nextCursor);
    }
    setMoreBusy(false);
  }
  function change(patch: Partial<BotMedia>) {
    onChange({ media: { ...media, ...patch } });
  }
  function insert(target: "url" | "caption", value: string) {
    const element = target === "url" ? url.current : caption.current,
      current = media[target] ?? "",
      at = element?.selectionStart ?? current.length,
      end = element?.selectionEnd ?? at;
    change({
      ...(target === "url" ? { assetId: null } : {}),
      [target]: current.slice(0, at) + value + current.slice(end),
    });
    requestAnimationFrame(() => {
      element?.focus();
      element?.setSelectionRange(at + value.length, at + value.length);
    });
  }
  async function upload(selected: File) {
    setUploading(true);
    onUploading(true);
    setError("");
    const limit =
      (media.type === "image" ? 5 : media.type === "document" ? 100 : 16) *
      1024 *
      1024;
    if (selected.size > limit) {
      setError("This file exceeds the selected media type's limit.");
      setUploading(false);
      onUploading(false);
      return;
    }
    const result = await uploadMedia(selected, media.type);
    if (result.error) setError(result.error.message);
    else
      change({
        assetId: result.data!.id,
        url: "",
        filename: result.data!.filename,
      });
    setUploading(false);
    onUploading(false);
    if (file.current) file.current.value = "";
  }
  return (
    <div className="space-y-5">
      {error && (
        <p
          role="alert"
          className="rounded-lg border border-destructive/30 p-3 text-sm text-destructive"
        >
          {error}
        </p>
      )}
      <label className="block space-y-2 text-sm font-medium">
        Media type
        <select
          aria-label="Media type"
          className="h-11 w-full rounded-lg border border-input bg-background px-3"
          value={media.type}
          disabled={disabled || uploading}
          onChange={(e) =>
            change({
              type: e.target.value as MediaType,
              assetId: null,
              url: "",
              filename: "",
              caption: e.target.value === "audio" ? "" : media.caption,
            })
          }
        >
          {(headerOnly
            ? ["image", "video", "document"]
            : ["image", "video", "audio", "document"]
          ).map((type) => (
            <option key={type} value={type}>
              {type[0].toUpperCase() + type.slice(1)}
            </option>
          ))}
        </select>
      </label>
      <div className="space-y-2">
        <label
          htmlFor={`media-url-${node.key}`}
          className="text-sm font-medium"
        >
          File URL
        </label>
        <div className="flex flex-wrap justify-end gap-2">
          <Button
            size="sm"
            variant="ghost"
            className="h-7 px-1 text-xs text-emerald-700"
            disabled={disabled || uploading}
            onClick={() => file.current?.click()}
          >
            <Upload className="size-3" />
            {uploading ? "Uploading…" : "Upload"}
          </Button>
          <Button
            size="sm"
            variant="ghost"
            className="h-7 px-1 text-xs text-emerald-700"
            disabled={disabled || uploading}
            onClick={() => {
              setAssets([]);
              setNextCursor(null);
              setGallery(true);
            }}
          >
            <Images className="size-3" />
            Gallery
          </Button>
          <VariablePicker
            disabled={disabled || uploading}
            label="Insert a value into file URL"
            onInsert={(value) => insert("url", value)}
          />
        </div>
        <input
          ref={file}
          type="file"
          className="sr-only"
          aria-label="Upload media file"
          accept={mediaAccept[media.type]}
          disabled={disabled || uploading}
          onChange={(e) => {
            const selected = e.target.files?.[0];
            if (selected) void upload(selected);
          }}
        />
        {media.assetId ? (
          <div className="flex items-center gap-2 rounded-lg border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-900">
            <Icon className="size-5 shrink-0" />
            <span className="min-w-0 flex-1 truncate">
              {media.filename || "Selected gallery file"}
            </span>
            <Button
              aria-label="Remove selected media"
              variant="ghost"
              size="icon-sm"
              disabled={disabled || uploading}
              onClick={() => change({ assetId: null, filename: "" })}
            >
              <X className="size-4" />
            </Button>
          </div>
        ) : (
          <Input
            ref={url}
            id={`media-url-${node.key}`}
            aria-label="File URL"
            placeholder="https://example.com/photo.jpg"
            value={media.url ?? ""}
            maxLength={2048}
            disabled={disabled || uploading}
            onChange={(e) => change({ url: e.target.value })}
          />
        )}
        <p className="text-xs leading-relaxed text-muted-foreground">
          Upload a file or paste a public https:// link. To send each contact
          their own file, use <strong>Insert a value</strong>.
        </p>
        <p className="text-xs text-muted-foreground">
          {mediaLimits[media.type]}
        </p>
      </div>
      {!headerOnly && media.type !== "audio" && (
        <div className="space-y-2">
          <div className="flex items-center justify-between">
            <label
              htmlFor={`media-caption-${node.key}`}
              className="text-sm font-medium"
            >
              Caption (optional)
            </label>
            <VariablePicker
              disabled={disabled || uploading}
              label="Insert a value into caption"
              onInsert={(value) => insert("caption", value)}
            />
          </div>
          <Textarea
            ref={caption}
            id={`media-caption-${node.key}`}
            aria-label="Caption (optional)"
            rows={3}
            value={media.caption ?? ""}
            maxLength={1024}
            disabled={disabled || uploading}
            onChange={(e) => change({ caption: e.target.value })}
          />
        </div>
      )}
      {media.type === "document" && (
        <label className="block space-y-2 text-sm font-medium">
          Filename (optional)
          <Input
            aria-label="Filename (optional)"
            value={media.filename ?? ""}
            maxLength={255}
            disabled={disabled || uploading}
            onChange={(e) => change({ filename: e.target.value })}
          />
        </label>
      )}
      <Dialog open={gallery} onOpenChange={setGallery}>
        <DialogContent className="sm:max-w-xl">
          <DialogTitle>Media gallery</DialogTitle>
          <DialogDescription>
            Choose a {media.type} from this workspace.
          </DialogDescription>
          {error && (
            <p role="alert" className="text-sm text-destructive">
              {error}
            </p>
          )}
          <div className="max-h-80 space-y-2 overflow-y-auto">
            {assets.map((asset) => (
              <button
                key={asset.id}
                type="button"
                disabled={disabled || uploading}
                className="flex w-full items-center gap-3 rounded-lg border border-border p-3 text-left hover:bg-muted"
                onClick={() => {
                  change({
                    assetId: asset.id,
                    url: "",
                    filename: asset.filename,
                  });
                  setGallery(false);
                }}
              >
                <Icon className="size-6 shrink-0 text-sky-700" />
                <span className="min-w-0 flex-1">
                  <span className="block truncate text-sm font-medium">
                    {asset.filename}
                  </span>
                  <span className="text-xs text-muted-foreground">
                    {(asset.byteSize / 1024).toFixed(1)} KB ·{" "}
                    {new Date(asset.createdAt).toLocaleDateString()}
                  </span>
                </span>
              </button>
            ))}
            {nextCursor && (
              <Button
                variant="outline"
                className="w-full"
                disabled={moreBusy}
                onClick={loadMore}
              >
                {moreBusy ? "Loading…" : "Load more files"}
              </Button>
            )}
            {assets.length === 0 && (
              <p className="p-4 text-sm text-muted-foreground">
                No files of this type yet. Upload one first.
              </p>
            )}
          </div>
        </DialogContent>
      </Dialog>
    </div>
  );
}
