"use client";
import { createContext, useContext, useEffect, useState } from "react";
import { Plus, Search } from "lucide-react";
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover";
import { Input } from "@/components/ui/input";
import { Button } from "@/components/ui/button";
import { loadVariables, type ContactVariable } from "@/lib/api/contact-fields";

export const FlowVariablesContext = createContext<ContactVariable[]>([]);

export function VariablePicker({
  onInsert,
  disabled = false,
  label = "Insert a value",
}: {
  onInsert: (value: string) => void;
  disabled?: boolean;
  label?: string;
}) {
  const [open, setOpen] = useState(false),
    [query, setQuery] = useState("");
  const [values, setValues] = useState<ContactVariable[]>([]),
    [error, setError] = useState("");
  useEffect(() => {
    if (!open) return;
    let cancelled = false;
    loadVariables().then((result) => {
      if (cancelled) return;
      setError(result.error?.message ?? "");
      setValues(result.data?.variables ?? []);
    });
    return () => {
      cancelled = true;
    };
  }, [open]);
  const flowValues = useContext(FlowVariablesContext);
  const filtered = [...values, ...flowValues].filter((v) =>
    `${v.label} ${v.key}`.toLowerCase().includes(query.toLowerCase()),
  );
  return (
    <Popover
      open={open}
      onOpenChange={(value) => {
        setOpen(value);
        if (value) setQuery("");
      }}
    >
      <PopoverTrigger
        render={
          <Button
            type="button"
            aria-label={label}
            variant="ghost"
            size="sm"
            disabled={disabled}
            className="h-7 px-1 text-xs text-emerald-700 dark:text-emerald-400"
          />
        }
      >
        <Plus className="size-3" />
        Insert a value
      </PopoverTrigger>
      <PopoverContent aria-hidden={!open} align="end" className="w-72 p-2">
        <div className="relative">
          <Search className="absolute left-2 top-3 size-4 text-muted-foreground" />
          <Input
            aria-label="Search values"
            placeholder="Search values"
            className="pl-8"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
        </div>
        <div aria-label="Contact values" className="max-h-72 overflow-y-auto">
          {error && (
            <p role="alert" className="p-2 text-sm">
              {error}
            </p>
          )}
          {["Contact", "Custom fields", "Flow variables"].map((group) => (
            <div key={group}>
              {filtered.some((v) => v.group === group) && (
                <h3 className="px-2 py-2 text-xs font-semibold text-muted-foreground">
                  {group}
                </h3>
              )}
              {filtered
                .filter((v) => v.group === group)
                .map((value) => (
                  <button
                    type="button"
                    key={value.key}
                    className="block w-full rounded-md px-3 py-2 text-left text-sm hover:bg-muted focus-visible:bg-muted"
                    onClick={() => {
                      onInsert(`{{${value.key}}}`);
                      setOpen(false);
                    }}
                  >
                    {value.label}
                    <span className="block text-[10px] text-muted-foreground">
                      {value.key}
                    </span>
                  </button>
                ))}
            </div>
          ))}
          {!error && filtered.length === 0 && (
            <p className="p-3 text-sm text-muted-foreground">
              No matching values.
            </p>
          )}
        </div>
      </PopoverContent>
    </Popover>
  );
}
