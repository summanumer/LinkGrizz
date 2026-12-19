"use client";
import { useContext, useEffect, useRef, useState } from "react";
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
  emptyHttpConfig,
  type BotNode,
  type HttpConfig,
} from "@/lib/api/flows";
import { loadFields, type ContactField } from "@/lib/api/contact-fields";
import {
  loadHttpCalls,
  loadHttpCall,
  testHttp,
  revealHttp,
  loadSigning,
  revealSigning,
  rotateSigning,
  loadHttpContacts,
  type HttpCall,
  type HttpContact,
  type SigningMetadata,
} from "@/lib/api/http-requests";
import {
  hasProtectedHttpValue,
  concealHttpUrl,
  mergeRevealedHttp,
} from "./http-config-display";
import { VariablePicker, FlowVariablesContext } from "./variable-picker";

export function HttpStepIcon({ className = "size-5" }: { className?: string }) {
  return (
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.7"
      strokeLinecap="round"
      strokeLinejoin="round"
      className={`${className} text-pink-600`}
      aria-hidden="true"
    >
      <rect x="2" y="3" width="18" height="15" rx="2" />
      <path d="M2 7h18M8 10l-3 3 3 3m5-6 3 3-3 3M18 17h5m-2-2 2 2-2 2" />
    </svg>
  );
}
const selectClass =
  "h-11 w-full rounded-md border border-input bg-background px-3 text-sm";
const example = {
  id: "00000000-0000-0000-0000-000000000001",
  name: "Alex Example",
  first_name: "Alex",
  last_name: "Example",
  phone: "+15550100123",
  email: "alex@example.com",
  country: null,
  opt_in: false,
  labels: [],
  custom_fields: {},
  answers: {},
};
const terminal = (c: HttpCall) => !["pending", "sending"].includes(c.status);
export function HttpRequestSettings({
  node,
  nodes,
  flowId,
  revision,
  disabled,
  onChange,
  onDelete,
}: {
  node: BotNode;
  nodes: BotNode[];
  flowId: string;
  revision: number;
  disabled: boolean;
  onChange: (patch: Partial<BotNode>) => void;
  onDelete: () => void;
}) {
  const config = node.httpRequest ?? emptyHttpConfig();
  const [fields, setFields] = useState<ContactField[]>([]),
    [error, setError] = useState(""),
    [exampleOpen, setExampleOpen] = useState(false);
  const [signing, setSigning] = useState<SigningMetadata | null>(null),
    [secret, setSecret] = useState(""),
    [signBusy, setSignBusy] = useState(false);
  const [calls, setCalls] = useState<HttpCall[]>([]),
    [cursor, setCursor] = useState<string | null>(null),
    [call, setCall] = useState<HttpCall | null>(null),
    [testBusy, setTestBusy] = useState(false);
  const [query, setQuery] = useState(""),
    [contacts, setContacts] = useState<HttpContact[]>([]),
    [contactCursor, setContactCursor] = useState<string | null>(null),
    [contactId, setContactId] = useState("");
  const [selectedContact, setSelectedContact] = useState<HttpContact | null>(
    null,
  );
  const [signingNow, setSigningNow] = useState(() => Date.now());
  useEffect(() => {
    if (!signing?.previousUntil) return;
    const wait = Date.parse(signing.previousUntil) - Date.now();
    const timer = setTimeout(
      () => setSigningNow(Date.now()),
      Math.min(2147483647, Math.max(0, wait) + 1),
    );
    return () => clearTimeout(timer);
  }, [signing?.previousUntil]);
  const [variables, setVariables] = useState<Record<string, string>>({});
  const available = useContext(FlowVariablesContext);
  const address = useRef<HTMLInputElement>(null),
    body = useRef<HTMLTextAreaElement>(null),
    headerInputs = useRef<(HTMLInputElement | null)[]>([]);
  const protectedBaseline = useRef(config);
  const alive = useRef(true);
  useEffect(() => {
    alive.current = true;
    return () => {
      alive.current = false;
    };
  }, []);
  useEffect(() => {
    let cancelled = false;
    Promise.all([
      loadFields(),
      loadSigning(),
      loadHttpCalls(flowId, node.key),
    ]).then(([f, s, c]) => {
      if (cancelled) return;
      setFields(f.data?.fields ?? []);
      setSigning(s.data);
      setCalls(c.data?.calls ?? []);
      setCursor(c.data?.nextCursor ?? null);
      setError(f.error?.message ?? s.error?.message ?? c.error?.message ?? "");
    });
    return () => {
      cancelled = true;
    };
  }, [flowId, node.key]);
  useEffect(() => {
    let cancelled = false;
    const timer = setTimeout(() => {
      loadHttpContacts(query).then((r) => {
        if (cancelled) return;
        setContacts(r.data?.contacts ?? []);
        setContactCursor(r.data?.nextCursor ?? null);
        if (r.error) setError(r.error.message);
      });
    }, 250);
    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [query]);
  useEffect(() => {
    if (!call || terminal(call)) return;
    let cancelled = false;
    const timer = setTimeout(async () => {
      const r = await loadHttpCall(flowId, call.id);
      if (cancelled) return;
      if (r.error) {
        setError(r.error.message);
        setTestBusy(false);
      } else {
        setCall(r.data);
        if (r.data && terminal(r.data)) {
          setTestBusy(false);
          const list = await loadHttpCalls(flowId, node.key);
          if (!cancelled) {
            setCalls(list.data?.calls ?? []);
            setCursor(list.data?.nextCursor ?? null);
          }
        }
      }
    }, 1000);
    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [call, flowId, node.key]);
  function change(patch: Partial<HttpConfig>) {
    if (!disabled)
      onChange({ httpRequest: { ...config, ...patch }, nextNodeKey: "" });
  }
  function insert(
    value: string,
    element: HTMLInputElement | HTMLTextAreaElement | null,
    token: string,
    save: (value: string) => void,
  ) {
    const start = element?.selectionStart ?? value.length,
      end = element?.selectionEnd ?? start;
    save(value.slice(0, start) + token + value.slice(end));
    requestAnimationFrame(() => {
      element?.focus();
      element?.setSelectionRange(start + token.length, start + token.length);
    });
  }
  async function sendTest() {
    if (disabled || testBusy) return;
    setError("");
    setTestBusy(true);
    const r = await testHttp(
      flowId,
      node.key,
      revision,
      config,
      contactId,
      Object.fromEntries(
        available.map((v) => [v.label, variables[v.key] ?? ""]),
      ),
    );
    if (!alive.current) return;
    if (r.error) {
      setError(r.error.message);
      setTestBusy(false);
    } else {
      setCall(r.data);
      if (r.data && terminal(r.data)) setTestBusy(false);
    }
  }
  async function revealConfig() {
    const r = await revealHttp(flowId, node.key, revision);
    if (!alive.current) return;
    if (r.error) setError(r.error.message);
    else if (r.data)
      change(
        mergeRevealedHttp(config, protectedBaseline.current, r.data.config),
      );
  }
  async function showSecret(copy = false) {
    if (!signing?.canManage || signBusy) return;
    setSignBusy(true);
    try {
      const r = await revealSigning();
      if (!alive.current) return;
      if (r.error) setError(r.error.message);
      else if (r.data) {
        if (copy) await navigator.clipboard.writeText(r.data.secret);
        else setSecret(r.data.secret);
      }
    } catch {
      setError("Could not copy the secret. Use Show to copy it manually.");
    } finally {
      if (alive.current) setSignBusy(false);
    }
  }
  async function rotate() {
    if (!signing?.canManage || signBusy) return;
    setSignBusy(true);
    const r = await rotateSigning();
    if (!alive.current) return;
    setSignBusy(false);
    if (r.error) setError(r.error.message);
    else {
      setSigning(r.data);
      setSecret("");
    }
  }
  async function moreCalls() {
    const r = await loadHttpCalls(flowId, node.key, cursor ?? "");
    if (!alive.current) return;
    if (r.error) setError(r.error.message);
    else {
      setCalls((c) => [...c, ...(r.data?.calls ?? [])]);
      setCursor(r.data?.nextCursor ?? null);
    }
  }
  const noBody = ["GET", "HEAD"].includes(config.method);
  return (
    <div className="space-y-6 min-w-0">
      {error && (
        <p role="alert" className="break-words text-sm text-destructive">
          {error}
        </p>
      )}
      <label className="block space-y-2 text-sm font-medium">
        Method
        <select
          aria-label="Method"
          className={selectClass}
          value={config.method}
          disabled={disabled}
          onChange={(e) =>
            change({ method: e.target.value as HttpConfig["method"] })
          }
        >
          {["GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS"].map(
            (m) => (
              <option key={m}>{m}</option>
            ),
          )}
        </select>
      </label>
      <div className="space-y-2">
        <div className="flex justify-between items-center">
          <label htmlFor="http-address" className="text-sm font-medium">
            Address
          </label>
          <VariablePicker
            disabled={disabled || hasProtectedHttpValue(config.url)}
            label="Insert a value into address"
            onInsert={(t) =>
              insert(config.url, address.current, t, (url) => change({ url }))
            }
          />
        </div>
        <Input
          id="http-address"
          aria-label="Address"
          ref={address}
          maxLength={2048}
          value={concealHttpUrl(config.url)}
          readOnly={hasProtectedHttpValue(config.url)}
          disabled={disabled}
          placeholder="https://example.com/webhook"
          onChange={(e) => change({ url: e.target.value })}
        />
        <p className="text-xs text-muted-foreground">
          Public HTTPS addresses only. Redirects are not followed.
        </p>
        <Button
          variant="ghost"
          size="sm"
          disabled={
            disabled ||
            (!hasProtectedHttpValue(config.url) &&
              !config.headers.some((h) => hasProtectedHttpValue(h.value)))
          }
          onClick={revealConfig}
        >
          Reveal saved address and header values
        </Button>
      </div>
      <div className="space-y-3">
        <h3 className="text-sm font-medium">Headers</h3>
        {config.headers.map((h, i) => (
          <div className="space-y-2 rounded-lg border bg-muted/30 p-3" key={i}>
            <Input
              aria-label={`Header name ${i + 1}`}
              readOnly={hasProtectedHttpValue(h.value)}
              placeholder="Header name"
              maxLength={100}
              value={h.name}
              disabled={disabled}
              onChange={(e) =>
                change({
                  headers: config.headers.map((v, j) =>
                    i === j ? { ...v, name: e.target.value } : v,
                  ),
                })
              }
            />
            {hasProtectedHttpValue(h.value) && (
              <p className="text-xs text-muted-foreground">
                Reveal saved values before renaming this header.
              </p>
            )}
            <div className="flex justify-end">
              <VariablePicker
                disabled={disabled || hasProtectedHttpValue(h.value)}
                label={`Insert a value into header ${i + 1}`}
                onInsert={(t) =>
                  insert(h.value, headerInputs.current[i], t, (value) =>
                    change({
                      headers: config.headers.map((v, j) =>
                        i === j ? { ...v, value } : v,
                      ),
                    }),
                  )
                }
              />
            </div>
            <Input
              aria-label={`Header value ${i + 1}`}
              ref={(el) => {
                headerInputs.current[i] = el;
              }}
              placeholder="Value"
              maxLength={1000}
              type={hasProtectedHttpValue(h.value) ? "password" : "text"}
              value={h.value}
              disabled={disabled}
              onChange={(e) =>
                change({
                  headers: config.headers.map((v, j) =>
                    i === j ? { ...v, value: e.target.value } : v,
                  ),
                })
              }
            />
            <Button
              variant="ghost"
              size="sm"
              disabled={disabled}
              onClick={() =>
                change({ headers: config.headers.filter((_, j) => i !== j) })
              }
              aria-label={`Remove header ${i + 1}`}
            >
              Remove header
            </Button>
          </div>
        ))}
        <Button
          variant="outline"
          disabled={disabled || config.headers.length >= 20}
          onClick={() =>
            change({ headers: [...config.headers, { name: "", value: "" }] })
          }
        >
          Add header
        </Button>
      </div>
      <div className="space-y-3">
        <h3 className="text-sm font-medium">Body</h3>
        <div className="flex rounded-lg bg-muted p-1 gap-1">
          {(
            [
              ["contact", "The contact"],
              ["custom", "Custom JSON"],
            ] as const
          ).map(([value, label]) => (
            <Button
              className="flex-1"
              key={value}
              variant={config.bodyType === value ? "outline" : "ghost"}
              disabled={disabled || noBody}
              onClick={() => change({ bodyType: value })}
            >
              {label}
            </Button>
          ))}
        </div>
        {noBody && (
          <p className="text-xs text-muted-foreground">
            GET and HEAD requests have no body.
          </p>
        )}
        {config.bodyType === "contact" ? (
          <>
            <p className="text-xs text-muted-foreground">
              Sends this contact as JSON, including their name, phone, email,
              opt-in, labels, custom fields and answers given in this flow.
            </p>
            <Button
              variant="ghost"
              size="sm"
              onClick={() => setExampleOpen(true)}
            >
              See an example
            </Button>
          </>
        ) : (
          <>
            <div className="flex justify-end">
              <VariablePicker
                disabled={disabled || noBody}
                label="Insert a value into JSON body"
                onInsert={(t) =>
                  insert(config.body, body.current, t, (value) =>
                    change({ body: value }),
                  )
                }
              />
            </div>
            <Textarea
              aria-label="Custom JSON body"
              ref={body}
              className="min-h-36 font-mono text-xs"
              disabled={disabled || noBody}
              value={config.body}
              onChange={(e) => change({ body: e.target.value })}
            />
            <p className="text-xs text-muted-foreground">
              Insert values inside JSON strings. Quotes and newlines are escaped
              safely.
            </p>
          </>
        )}
      </div>
      <div className="space-y-3">
        <h3 className="text-sm font-medium">Save from the reply</h3>
        {config.mappings.map((m, i) => (
          <div className="space-y-2 rounded-lg border bg-muted/50 p-3" key={i}>
            <label className="block text-xs">
              Read
              <Input
                aria-label={`Read response path ${i + 1}`}
                placeholder="coupon.code"
                maxLength={200}
                value={m.path}
                disabled={disabled}
                onChange={(e) =>
                  change({
                    mappings: config.mappings.map((v, j) =>
                      i === j ? { ...v, path: e.target.value } : v,
                    ),
                  })
                }
              />
            </label>
            <label className="block text-xs">
              Save to
              <select
                aria-label={`Save response to ${i + 1}`}
                className={selectClass}
                value={m.target}
                disabled={disabled}
                onChange={(e) =>
                  change({
                    mappings: config.mappings.map((v, j) =>
                      i === j
                        ? {
                            ...v,
                            target: e.target.value as "variable" | "custom",
                            name: "",
                          }
                        : v,
                    ),
                  })
                }
              >
                <option value="variable">A variable</option>
                <option value="custom">Custom field</option>
              </select>
            </label>
            <label className="block text-xs">
              Name
              {m.target === "variable" ? (
                <Input
                  aria-label={`Mapping name ${i + 1}`}
                  maxLength={50}
                  placeholder="coupon"
                  value={m.name}
                  disabled={disabled}
                  onChange={(e) =>
                    change({
                      mappings: config.mappings.map((v, j) =>
                        i === j ? { ...v, name: e.target.value } : v,
                      ),
                    })
                  }
                />
              ) : (
                <select
                  className={selectClass}
                  aria-label={`Mapping custom field ${i + 1}`}
                  value={m.name}
                  disabled={disabled}
                  onChange={(e) =>
                    change({
                      mappings: config.mappings.map((v, j) =>
                        i === j ? { ...v, name: e.target.value } : v,
                      ),
                    })
                  }
                >
                  <option value="">Choose a custom field</option>
                  {fields.map((f) => (
                    <option value={f.key} key={f.id}>
                      {f.name} ({f.type})
                    </option>
                  ))}
                </select>
              )}
            </label>
            <Button
              size="sm"
              variant="ghost"
              disabled={disabled}
              aria-label={`Remove mapping ${i + 1}`}
              onClick={() =>
                change({ mappings: config.mappings.filter((_, j) => i !== j) })
              }
            >
              Remove value
            </Button>
          </div>
        ))}
        <Button
          variant="outline"
          disabled={disabled || config.mappings.length >= 20}
          onClick={() =>
            change({
              mappings: [
                ...config.mappings,
                { path: "", target: "variable", name: "" },
              ],
            })
          }
        >
          Add a value
        </Button>
        <p className="text-xs text-muted-foreground">
          Saved only on Success. Paths look like coupon.code or items[0].id. All
          values must be valid before any are saved. Custom fields must match
          their text, number, date or dropdown type.
        </p>
      </div>
      <p className="text-xs text-muted-foreground">
        <strong>Success</strong> is a 2xx reply within 10 seconds with valid
        mappings. Everything else takes <strong>Failure</strong>.
      </p>
      <label className="flex gap-3 text-sm">
        <input
          type="checkbox"
          checked={config.retry}
          disabled={disabled}
          onChange={(e) => change({ retry: e.target.checked })}
        />
        <span>
          If it fails, try again
          <span className="block mt-1 text-xs text-muted-foreground">
            One retry for temporary errors. The receiver must honor
            Idempotency-Key to prevent duplicate external actions.
          </span>
        </span>
      </label>
      <details className="space-y-3">
        <summary className="cursor-pointer text-sm font-medium">
          Signed requests
        </summary>
        <p className="text-xs text-muted-foreground">
          Every request is signed so your server can verify it came from this
          workspace.
        </p>
        <div className="rounded-lg border p-3 space-y-3">
          <h4 className="text-sm font-medium">Current secret</h4>
          <code className="block break-all rounded bg-muted p-2 text-xs">
            {secret || "whsec_************************"}
          </code>
          {signing?.canManage ? (
            <>
              <div className="flex gap-2">
                <Button
                  size="sm"
                  variant="outline"
                  disabled={signBusy}
                  onClick={() => (secret ? setSecret("") : showSecret())}
                >
                  {secret ? "Hide" : "Show"}
                </Button>
                <Button
                  size="sm"
                  variant="outline"
                  disabled={signBusy}
                  onClick={() => showSecret(true)}
                >
                  Copy
                </Button>
              </div>
              <div className="border-t pt-3 space-y-2">
                <h4 className="text-sm font-medium">Replace it</h4>
                <p className="text-xs text-muted-foreground">
                  The old secret keeps signing for 24 hours, so you can switch
                  your server over.
                </p>
                <Button
                  size="sm"
                  variant="outline"
                  disabled={
                    signBusy ||
                    (!!signing.previousUntil &&
                      new Date(signing.previousUntil).getTime() > signingNow)
                  }
                  onClick={rotate}
                >
                  Create a new secret
                </Button>
                {signing.previousUntil && (
                  <p className="text-xs text-muted-foreground">
                    Previous secret valid until{" "}
                    {new Date(signing.previousUntil).toLocaleString()}.
                  </p>
                )}
              </div>
            </>
          ) : (
            <p className="text-xs text-muted-foreground">
              Only workspace owners and admins can show or replace the signing
              secret.
            </p>
          )}
        </div>
      </details>
      <div className="space-y-3">
        <h3 className="text-sm font-medium">Test it</h3>
        <p className="text-xs text-muted-foreground">
          Save a new HTTP step before testing it. Later tests can use unsaved
          changes to its configuration.
        </p>
        <Input
          aria-label="Search test contacts"
          placeholder="Search subscribers"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
        />
        <select
          aria-label="Test contact"
          className={selectClass}
          value={contactId}
          disabled={testBusy || disabled}
          onChange={(e) => {
            setContactId(e.target.value);
            setSelectedContact(
              contacts.find((c) => c.id === e.target.value) ?? null,
            );
          }}
        >
          <option value="">A pretend contact</option>
          {[
            ...(selectedContact &&
            !contacts.some((c) => c.id === selectedContact.id)
              ? [selectedContact]
              : []),
            ...contacts,
          ].map((c) => (
            <option value={c.id} key={c.id}>
              {c.fullName || c.phone} {c.phone}
            </option>
          ))}
        </select>
        {contactCursor && (
          <Button
            variant="ghost"
            size="sm"
            onClick={async () => {
              const r = await loadHttpContacts(query, contactCursor);
              if (!alive.current) return;
              if (r.error) setError(r.error.message);
              else {
                setContacts((c) => [...c, ...(r.data?.contacts ?? [])]);
                setContactCursor(r.data?.nextCursor ?? null);
              }
            }}
          >
            Load more subscribers
          </Button>
        )}
        {available.map((v) => (
          <label className="block text-xs" key={v.key}>
            Test value: {v.label}
            <Input
              aria-label={`Test variable ${v.label}`}
              disabled={disabled || testBusy}
              value={variables[v.key] ?? ""}
              onChange={(e) =>
                setVariables({ ...variables, [v.key]: e.target.value })
              }
            />
          </label>
        ))}
        <p className="text-xs text-amber-700 dark:text-amber-300">
          This sends a real external request. The target can perform real
          actions. Preview mappings are never saved to the contact. Successor
          steps are not run.
        </p>
        <Button
          variant="outline"
          disabled={disabled || testBusy || !config.url.trim()}
          onClick={sendTest}
        >
          {testBusy ? "Sending test request..." : "Send a test request"}
        </Button>
        {call && (
          <div
            role="status"
            className="rounded-lg border p-3 space-y-2 text-xs"
          >
            <p>
              {call.test ? "Test" : "Call"}: {call.status}{" "}
              {call.httpStatus ? ` - HTTP ${call.httpStatus}` : ""}
            </p>
            {call.error && <p>{call.error}</p>}
            {call.attemptResults?.map((a) => (
              <div className="rounded border p-2 space-y-1" key={a.attempt}>
                <p>
                  Attempt {a.attempt}: HTTP {a.httpStatus ?? "?"} |{" "}
                  {a.durationMs ?? "?"} ms
                </p>
                <p>
                  {a.contentType ?? "No content type"} ? {a.responseBytes ?? 0}{" "}
                  bytes
                </p>
                {a.error && <p>{a.error}</p>}
              </div>
            ))}
            {call.mappings.map((m, i) => (
              <p className="break-words" key={i}>
                {m.path} to {m.target}: {m.name}
                {m.status ? ` - ${m.status.replaceAll("_", " ")}` : ""}
                {m.error ? ` - ${m.error}` : ""}
              </p>
            ))}
            {call.preview && (
              <>
                <h4 className="font-medium">
                  Mapping preview (expires after 10 minutes)
                </h4>
                <pre className="whitespace-pre-wrap break-all">
                  {JSON.stringify(call.preview, null, 2)}
                </pre>
              </>
            )}
          </div>
        )}
      </div>
      <div className="space-y-3">
        <h3 className="text-sm font-medium">Recent calls</h3>
        <Button
          size="sm"
          variant="ghost"
          onClick={async () => {
            const r = await loadHttpCalls(flowId, node.key);
            if (!alive.current) return;
            if (r.error) setError(r.error.message);
            else {
              setCalls(r.data?.calls ?? []);
              setCursor(r.data?.nextCursor ?? null);
            }
          }}
        >
          Refresh calls
        </Button>
        {!calls.length && (
          <p className="text-xs text-muted-foreground">
            No calls yet. They show here once the step runs, or after a test.
          </p>
        )}
        {calls.map((c) => (
          <details className="rounded-lg border p-3 text-xs" key={c.id}>
            <summary className="cursor-pointer break-words">
              {c.test ? "Test" : "Live"} - {c.status} - {c.method} {c.address}
              <span className="block mt-1 text-muted-foreground">
                {new Date(c.createdAt).toLocaleString()} - {c.attempts} attempts
                - {c.durationMs ?? "-"} ms - HTTP {c.httpStatus ?? "-"}
              </span>
            </summary>
            {c.error && <p className="mt-2">{c.error}</p>}
            {c.mappings.map((m, i) => (
              <p className="mt-2 break-words" key={i}>
                {m.path} to {m.target}: {m.name}
                {m.status ? ` - ${m.status.replaceAll("_", " ")}` : ""}
                {m.error ? ` - ${m.error}` : ""}
              </p>
            ))}
            <Button
              variant="ghost"
              size="sm"
              onClick={async () => {
                const r = await loadHttpCall(flowId, c.id);
                if (!alive.current) return;
                if (r.error) setError(r.error.message);
                else setCall(r.data);
              }}
            >
              View call details
            </Button>
          </details>
        ))}
        {cursor && (
          <Button size="sm" variant="outline" onClick={moreCalls}>
            Load older calls
          </Button>
        )}
      </div>
      <div className="border-t pt-5 space-y-4">
        <h3 className="text-xs font-semibold uppercase text-muted-foreground">
          Next steps
        </h3>
        {(["success", "failure"] as const).map((branch) => (
          <label
            key={branch}
            className={`block space-y-2 text-sm font-medium ${branch === "success" ? "text-emerald-700" : "text-red-600"}`}
          >
            {branch === "success" ? "Success" : "Failure"}
            <select
              aria-label={`${branch === "success" ? "Success" : "Failure"} next step`}
              className={selectClass}
              value={config[`${branch}NodeKey`]}
              disabled={disabled}
              onChange={(e) => change({ [`${branch}NodeKey`]: e.target.value })}
            >
              <option value="">Connect a step</option>
              {nodes
                .filter((n) => n.key !== node.key && n.type !== "start")
                .map((n) => (
                  <option key={n.key} value={n.key}>
                    {n.type === "end"
                      ? "End"
                      : `${n.type.replaceAll("_", " ")} - ${n.text.slice(0, 28) || n.key}`}
                  </option>
                ))}
            </select>
          </label>
        ))}
      </div>
      <Button
        className="w-full text-destructive"
        variant="outline"
        disabled={disabled}
        onClick={onDelete}
      >
        Delete step
      </Button>
      <Dialog open={exampleOpen} onOpenChange={setExampleOpen}>
        <DialogContent>
          <DialogTitle>The contact body</DialogTitle>
          <DialogDescription>
            Fictional example of one contact, never your subscriber list.
          </DialogDescription>
          <pre className="max-h-96 overflow-auto whitespace-pre-wrap break-all rounded bg-muted p-4 text-xs">
            {JSON.stringify(example, null, 2)}
          </pre>
        </DialogContent>
      </Dialog>
    </div>
  );
}
