"use client";
import { useRef } from "react";
import { Plus, Trash2, X, Minus } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import type { BotNode, BotButtons } from "@/lib/api/flows";
import { VariablePicker } from "./variable-picker";
import { MediaStepSettings } from "./media-step-settings";

export function ButtonsSettings({
  node,
  nodes,
  disabled,
  onChange,
  onUploading,
  onDelete,
}: {
  node: BotNode;
  nodes: BotNode[];
  disabled: boolean;
  onChange: (patch: Partial<BotNode>) => void;
  onUploading: (busy: boolean) => void;
  onDelete: () => void;
}) {
  const b: BotButtons = node.buttons ?? {
    choices: [{ id: "option_1", label: "Option 1", nextNodeKey: "" }],
    footer: "",
    carryOn: false,
    header: null,
  };
  const prompt = useRef<HTMLTextAreaElement>(null),
    footer = useRef<HTMLInputElement>(null);
  function change(patch: Partial<BotButtons>) {
    onChange({ buttons: { ...b, ...patch } });
  }
  function insert(target: "prompt" | "footer", token: string) {
    const el = target === "prompt" ? prompt.current : footer.current,
      value = target === "prompt" ? node.text : (b.footer ?? ""),
      at = el?.selectionStart ?? value.length,
      end = el?.selectionEnd ?? at,
      next = value.slice(0, at) + token + value.slice(end);
    if (target === "prompt") onChange({ text: next });
    else change({ footer: next });
    requestAnimationFrame(() => {
      el?.focus();
      el?.setSelectionRange(at + token.length, at + token.length);
    });
  }
  function destination(
    label: string,
    value: string,
    update: (next: string) => void,
  ) {
    return (
      <label className="block space-y-2 text-sm font-medium">
        {label}
        <select
          aria-label={label}
          className="h-11 w-full rounded-lg border border-input bg-background px-3 font-normal"
          disabled={disabled}
          value={value}
          onChange={(e) => update(e.target.value)}
        >
          <option value="">+ Connect</option>
          {nodes
            .filter((n) => n.key !== node.key && n.type !== "start")
            .map((n) => (
              <option key={n.key} value={n.key}>
                {n.type === "end" ? "End" : n.text.slice(0, 32) || n.key}
              </option>
            ))}
        </select>
      </label>
    );
  }
  return (
    <div className="space-y-5">
      {!b.header ? (
        <Button
          type="button"
          variant="outline"
          className="w-full border-dashed text-xs"
          disabled={disabled}
          onClick={() =>
            change({
              header: {
                type: "image",
                url: "",
                assetId: null,
                caption: "",
                filename: "",
              },
            })
          }
        >
          <Plus className="size-4" />
          Add a picture, video or document on top
        </Button>
      ) : (
        <div className="space-y-3 rounded-lg border border-violet-200 p-3">
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-semibold">Media on top</h3>
            <Button
              type="button"
              aria-label="Remove header media"
              variant="ghost"
              size="icon-sm"
              disabled={disabled}
              onClick={() => change({ header: null })}
            >
              <X className="size-4" />
            </Button>
          </div>
          <MediaStepSettings
            headerOnly
            node={{ ...node, media: b.header }}
            disabled={disabled}
            onChange={(patch) => change({ header: patch.media ?? null })}
            onUploading={onUploading}
          />
        </div>
      )}
      <div className="space-y-2">
        <div className="flex items-center justify-between">
          <label htmlFor="buttons-prompt" className="text-sm font-medium">
            Prompt
          </label>
          <VariablePicker
            disabled={disabled}
            label="Insert a value into button prompt"
            onInsert={(t) => insert("prompt", t)}
          />
        </div>
        <Textarea
          id="buttons-prompt"
          ref={prompt}
          value={node.text}
          maxLength={4096}
          disabled={disabled}
          rows={4}
          placeholder="Pick an option:"
          onChange={(e) => onChange({ text: e.target.value })}
        />
        <p className="text-xs text-muted-foreground">
          Up to 1,024 characters after inserting values.
        </p>
      </div>
      <div className="space-y-2">
        <div className="flex items-center justify-between">
          <label htmlFor="buttons-footer" className="text-sm font-medium">
            Footer (optional)
          </label>
          <VariablePicker
            disabled={disabled}
            label="Insert a value into buttons footer"
            onInsert={(t) => insert("footer", t)}
          />
        </div>
        <Input
          id="buttons-footer"
          ref={footer}
          value={b.footer ?? ""}
          maxLength={1000}
          disabled={disabled}
          placeholder="Prices include tax"
          onChange={(e) => change({ footer: e.target.value })}
        />
        <p className="text-xs text-muted-foreground">
          Up to 60 characters after inserting values.
        </p>
      </div>
      <div className="space-y-3">
        <h3 className="text-sm font-medium">Buttons ({b.choices.length}/3)</h3>
        {b.choices.map((choice, i) => (
          <div className="flex items-center gap-2" key={choice.id}>
            <Input
              aria-label={`Button ${i + 1} text`}
              maxLength={20}
              disabled={disabled}
              value={choice.label}
              onChange={(e) =>
                change({
                  choices: b.choices.map((c) =>
                    c.id === choice.id ? { ...c, label: e.target.value } : c,
                  ),
                })
              }
            />
            <Button
              type="button"
              variant="ghost"
              size="icon-sm"
              aria-label={`Remove button ${i + 1}`}
              disabled={disabled}
              onClick={() =>
                change({ choices: b.choices.filter((c) => c.id !== choice.id) })
              }
            >
              <Trash2 className="size-4" />
            </Button>
          </div>
        ))}
        <Button
          type="button"
          variant="outline"
          className="w-full rounded-full"
          disabled={disabled || b.choices.length >= 3}
          onClick={() =>
            change({
              choices: [
                ...b.choices,
                {
                  id: `button_${crypto.randomUUID().slice(0, 8)}`,
                  label: `Option ${b.choices.length + 1}`,
                  nextNodeKey: "",
                },
              ],
            })
          }
        >
          <Plus className="size-4" />
          Add button
        </Button>
      </div>
      <label className="flex items-center justify-between gap-3 text-sm font-medium">
        Carry on without waiting
        <input
          type="checkbox"
          role="switch"
          aria-label="Carry on without waiting"
          className="h-5 w-9 accent-violet-600"
          disabled={disabled}
          checked={b.carryOn}
          onChange={(e) => change({ carryOn: e.target.checked })}
        />
      </label>
      <p className="-mt-3 text-xs leading-relaxed text-muted-foreground">
        {b.carryOn
          ? "The next step goes out right after this message. A tap on it later still takes that option’s path."
          : "Wait for their reply. A tap takes that button’s path; anything else takes No match / other."}
      </p>
      <div className="flex items-center justify-between border-t border-border pt-4">
        <span className="text-sm">Typing delay</span>
        <div
          className="flex items-center rounded-lg border text-xs text-muted-foreground"
          title="Typing delay is a later feature"
        >
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            disabled
            aria-label="Decrease button typing delay"
          >
            <Minus className="size-3" />
          </Button>
          <span>Off</span>
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            disabled
            aria-label="Increase button typing delay"
          >
            <Plus className="size-3" />
          </Button>
        </div>
      </div>
      <h3 className="border-t border-border pt-4 text-xs font-semibold uppercase tracking-wide text-muted-foreground">
        Next steps
      </h3>
      {b.choices.map((c, i) => (
        <div className="space-y-1" key={c.id}>
          {destination(
            `Next step for ${c.label || `Button ${i + 1}`}`,
            c.nextNodeKey,
            (next) =>
              change({
                choices: b.choices.map((item) =>
                  item.id === c.id ? { ...item, nextNodeKey: next } : item,
                ),
              }),
          )}
          <p className="text-xs text-muted-foreground">They tap it</p>
        </div>
      ))}
      {destination("No match / other", node.nextNodeKey, (next) =>
        onChange({ nextNodeKey: next }),
      )}
      <p className="text-xs text-muted-foreground">
        {b.carryOn
          ? "Also the next step when carrying on immediately."
          : "Instead of tapping a button."}
      </p>
      <Button
        type="button"
        variant="outline"
        className="w-full border-red-200 text-destructive"
        disabled={disabled}
        onClick={onDelete}
      >
        <Trash2 className="size-4" />
        Delete step
      </Button>
    </div>
  );
}
