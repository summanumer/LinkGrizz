"use client";
import { useRef } from "react";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import type { BotNode, BotLinkButton } from "@/lib/api/flows";
import { VariablePicker } from "./variable-picker";

export function LinkButtonSettings({
  node,
  disabled,
  onChange,
}: {
  node: BotNode;
  disabled: boolean;
  onChange: (patch: Partial<BotNode>) => void;
}) {
  const link: BotLinkButton = node.linkButton ?? {
    buttonText: "Open link",
    url: "",
    footer: "",
  };
  const message = useRef<HTMLTextAreaElement>(null),
    url = useRef<HTMLInputElement>(null),
    footer = useRef<HTMLTextAreaElement>(null);
  function change(patch: Partial<BotLinkButton>) {
    onChange({ linkButton: { ...link, ...patch } });
  }
  function insert(target: "message" | "url" | "footer", token: string) {
    const element =
      target === "message"
        ? message.current
        : target === "url"
          ? url.current
          : footer.current;
    const value = target === "message" ? node.text : (link[target] ?? ""),
      start = element?.selectionStart ?? value.length,
      end = element?.selectionEnd ?? start,
      next = value.slice(0, start) + token + value.slice(end);
    if (target === "message") onChange({ text: next });
    else change({ [target]: next });
    requestAnimationFrame(() => {
      element?.focus();
      element?.setSelectionRange(start + token.length, start + token.length);
    });
  }
  return (
    <div className="space-y-5">
      <div className="space-y-2">
        <div className="flex items-center justify-between">
          <label htmlFor="link-message" className="text-sm font-medium">
            Message
          </label>
          <VariablePicker
            disabled={disabled}
            label="Insert a value into link message"
            onInsert={(token) => insert("message", token)}
          />
        </div>
        <Textarea
          id="link-message"
          aria-label="Message"
          ref={message}
          className="min-h-28"
          value={node.text}
          maxLength={4096}
          disabled={disabled}
          placeholder="Check out our site:"
          onChange={(e) => onChange({ text: e.target.value })}
        />
        <p className="text-xs text-muted-foreground">
          Up to 1,024 characters after inserting values.
        </p>
      </div>
      <label className="block space-y-2 text-sm font-medium">
        Button text
        <Input
          aria-label="Button text"
          value={link.buttonText}
          maxLength={20}
          disabled={disabled}
          placeholder="Open link"
          onChange={(e) => change({ buttonText: e.target.value })}
        />
        <span className="text-xs font-normal text-muted-foreground">
          {link.buttonText.length}/20 characters
        </span>
      </label>
      <div className="space-y-2">
        <div className="flex items-center justify-between">
          <label htmlFor="link-url" className="text-sm font-medium">
            Link URL
          </label>
          <VariablePicker
            disabled={disabled}
            label="Insert a value into link URL"
            onInsert={(token) => insert("url", token)}
          />
        </div>
        <Input
          id="link-url"
          aria-label="Link URL"
          ref={url}
          value={link.url ?? ""}
          maxLength={2048}
          disabled={disabled}
          placeholder="https://"
          onChange={(e) => change({ url: e.target.value })}
        />
        <p className="text-xs leading-relaxed text-muted-foreground">
          To send each contact their own link, use{" "}
          <strong>Insert a value</strong>.
        </p>
      </div>
      <div className="space-y-2">
        <div className="flex items-center justify-between">
          <label htmlFor="link-footer" className="text-sm font-medium">
            Footer (optional)
          </label>
          <VariablePicker
            disabled={disabled}
            label="Insert a value into footer"
            onInsert={(token) => insert("footer", token)}
          />
        </div>
        <Textarea
          id="link-footer"
          aria-label="Footer (optional)"
          ref={footer}
          value={link.footer ?? ""}
          maxLength={1000}
          disabled={disabled}
          placeholder="Small print below the button"
          onChange={(e) => change({ footer: e.target.value })}
        />
        <p className="text-xs text-muted-foreground">
          Up to 60 characters after inserting values.
        </p>
      </div>
    </div>
  );
}
