"use client";
import { useEffect, useRef, useState } from "react";
import { Plus, X } from "lucide-react";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { Button } from "@/components/ui/button";
import type { BotNode, BotQuestion } from "@/lib/api/flows";
import { loadFields, type ContactField } from "@/lib/api/contact-fields";
import { VariablePicker } from "./variable-picker";

export function QuestionSettings({
  node,
  disabled,
  onChange,
}: {
  node: BotNode;
  disabled: boolean;
  onChange: (patch: Partial<BotNode>) => void;
}) {
  const q: BotQuestion = node.question ?? {
    expected: "text",
    variable: "answer",
    options: [],
    customField: "",
    allowSkip: false,
    invalidReply: "Please enter a valid answer.",
  };
  const [fields, setFields] = useState<ContactField[]>([]),
    [search, setSearch] = useState(""),
    [error, setError] = useState("");
  const question = useRef<HTMLTextAreaElement>(null),
    invalid = useRef<HTMLTextAreaElement>(null);
  useEffect(() => {
    let cancelled = false;
    loadFields().then((r) => {
      if (!cancelled) {
        setFields(r.data?.fields ?? []);
        setError(r.error?.message ?? "");
      }
    });
    return () => {
      cancelled = true;
    };
  }, []);
  function change(patch: Partial<BotQuestion>) {
    onChange({ question: { ...q, ...patch } });
  }
  function insert(target: "question" | "invalid", token: string) {
    const el = target === "question" ? question.current : invalid.current,
      value = target === "question" ? node.text : q.invalidReply,
      start = el?.selectionStart ?? value.length,
      end = el?.selectionEnd ?? start,
      next = value.slice(0, start) + token + value.slice(end);
    if (target === "question") onChange({ text: next });
    else change({ invalidReply: next });
    requestAnimationFrame(() => {
      el?.focus();
      el?.setSelectionRange(start + token.length, start + token.length);
    });
  }
  const compatible = fields.filter(
    (f) =>
      f.type === "text" ||
      (f.type === "number" && q.expected === "number") ||
      (f.type === "dropdown" &&
        q.expected === "choice" &&
        q.options.every((o) => f.options.includes(o))),
  );
  return (
    <div className="space-y-5">
      <div className="space-y-2">
        <div className="flex items-center justify-between">
          <label htmlFor="question-text" className="text-sm font-medium">
            Question to ask
          </label>
          <VariablePicker
            disabled={disabled}
            label="Insert a value into question"
            onInsert={(t) => insert("question", t)}
          />
        </div>
        <Textarea
          id="question-text"
          ref={question}
          value={node.text}
          disabled={disabled}
          maxLength={4096}
          placeholder="What can I help you with?"
          onChange={(e) => onChange({ text: e.target.value })}
        />
        <p className="text-xs text-muted-foreground">
          Up to 1,024 characters after inserting values, including the skip
          hint.
        </p>
      </div>
      <label className="block space-y-2 text-sm font-medium">
        Expected answer
        <select
          aria-label="Expected answer"
          className="h-11 w-full rounded-md border border-input bg-background px-3"
          disabled={disabled}
          value={q.expected}
          onChange={(e) =>
            change({
              expected: e.target.value as BotQuestion["expected"],
              customField: "",
              options:
                e.target.value === "choice" && q.options.length === 0
                  ? ["Option 1"]
                  : q.options,
            })
          }
        >
          <option value="text">Any text</option>
          <option value="email">Email address</option>
          <option value="phone">Phone number</option>
          <option value="number">Number</option>
          <option value="choice">Multiple choice</option>
        </select>
      </label>
      {q.expected === "choice" && (
        <div className="space-y-2">
          <h3 className="text-sm font-medium">Options</h3>
          <p className="text-xs text-muted-foreground">
            They can choose an option or type its exact text. Up to 10 options.
          </p>
          {q.options.map((option, i) => (
            <div key={i} className="flex gap-2">
              <Input
                aria-label={`Option ${i + 1}`}
                value={option}
                maxLength={24}
                disabled={disabled}
                onChange={(e) =>
                  change({
                    options: q.options.map((v, j) =>
                      i === j ? e.target.value : v,
                    ),
                    customField: "",
                  })
                }
              />
              <Button
                type="button"
                size="icon-sm"
                variant="ghost"
                aria-label={`Remove option ${i + 1}`}
                disabled={disabled}
                onClick={() =>
                  change({
                    options: q.options.filter((_, j) => i !== j),
                    customField: "",
                  })
                }
              >
                <X className="size-4" />
              </Button>
            </div>
          ))}
          <Button
            type="button"
            variant="outline"
            disabled={disabled || q.options.length >= 10}
            onClick={() =>
              change({
                options: [...q.options, `Option ${q.options.length + 1}`],
                customField: "",
              })
            }
          >
            <Plus className="size-4" />
            Add option
          </Button>
        </div>
      )}
      <label className="block space-y-2 text-sm font-medium">
        Save the answer to a variable
        <Input
          aria-label="Save the answer to a variable"
          value={q.variable}
          maxLength={50}
          disabled={disabled}
          onChange={(e) => change({ variable: e.target.value })}
        />
        <span className="block text-xs font-normal text-muted-foreground">
          Later messages can use it from Insert a value as{" "}
          {`{{flow.${q.variable || "answer"}}}`}. Use lowercase letters, numbers
          and underscores.
        </span>
      </label>
      <div className="space-y-2">
        <label htmlFor="answer-field" className="text-sm font-medium">
          Also save to a custom field (optional)
        </label>
        <Input
          aria-label="Search custom fields"
          placeholder="Search custom fields"
          value={search}
          disabled={disabled}
          onChange={(e) => setSearch(e.target.value)}
        />
        <select
          id="answer-field"
          aria-label="Also save to a custom field (optional)"
          className="h-11 w-full rounded-md border border-input bg-background px-3"
          disabled={disabled}
          value={q.customField ?? ""}
          onChange={(e) => change({ customField: e.target.value })}
        >
          <option value="">Don’t save to a field</option>
          {compatible
            .filter(
              (f) =>
                f.key === q.customField ||
                `${f.name} ${f.key}`
                  .toLowerCase()
                  .includes(search.toLowerCase()),
            )
            .map((f) => (
              <option key={f.id} value={f.key}>
                {f.name} ({f.key})
              </option>
            ))}
        </select>
        <p className="text-xs text-muted-foreground">
          Text fields accept all answers. Number and dropdown fields must match
          the expected answer.
        </p>
        {error && (
          <p role="alert" className="text-sm text-destructive">
            {error}
          </p>
        )}
      </div>
      <label className="flex items-start gap-3 text-sm">
        <input
          type="checkbox"
          className="mt-1"
          aria-label="Let the customer skip this option"
          checked={q.allowSkip}
          disabled={disabled}
          onChange={(e) => change({ allowSkip: e.target.checked })}
        />
        <span>
          Let the customer skip this option
          <span className="mt-1 block text-xs text-muted-foreground">
            They type skip. The custom field is kept unchanged.
          </span>
        </span>
      </label>
      <div className="space-y-2">
        <div className="flex items-center justify-between">
          <label htmlFor="invalid-answer" className="text-sm font-medium">
            Reply if the answer is invalid
          </label>
          <VariablePicker
            disabled={disabled}
            label="Insert a value into invalid reply"
            onInsert={(t) => insert("invalid", t)}
          />
        </div>
        <Textarea
          id="invalid-answer"
          ref={invalid}
          maxLength={4096}
          value={q.invalidReply}
          disabled={disabled}
          onChange={(e) => change({ invalidReply: e.target.value })}
        />
        <p className="text-xs text-muted-foreground">
          The question stays open until a valid answer or an allowed skip.
        </p>
      </div>
    </div>
  );
}
