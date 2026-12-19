"use client";
import { Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import type { BotNode } from "@/lib/api/flows";

export function ReplyStepActions({
  node,
  nodes,
  disabled,
  onConnect,
  onDelete,
}: {
  node: BotNode;
  nodes: BotNode[];
  disabled: boolean;
  onConnect: (key: string) => void;
  onDelete: () => void;
}) {
  return (
    <>
      <h3 className="border-t border-border pt-4 text-xs font-semibold uppercase tracking-wide text-muted-foreground">
        Next steps
      </h3>
      <label className="block space-y-2 text-sm">
        {node.type === "ask_question" ? "Answered" : "Then"}
        <select
          aria-label={node.type === "ask_question" ? "Answered" : "Then"}
          className="h-10 w-full rounded-md border border-input bg-background px-2"
          disabled={disabled}
          value={node.nextNodeKey}
          onChange={(e) => onConnect(e.target.value)}
        >
          <option value="">+ Connect</option>
          {nodes
            .filter((n) => n.key !== node.key && n.type !== "start")
            .map((n) => (
              <option key={n.key} value={n.key}>
                {n.type === "end"
                  ? "End"
                  : n.type === "send_link_button"
                    ? "Link button"
                    : n.type === "send_media"
                      ? "Send media"
                      : n.text.slice(0, 24) || n.key}
              </option>
            ))}
        </select>
      </label>
      <Button
        variant="outline"
        className="w-full border-red-200 text-destructive"
        disabled={disabled}
        onClick={onDelete}
      >
        <Trash2 className="size-4" />
        Delete step
      </Button>
    </>
  );
}
