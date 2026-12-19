import test from "node:test";
import assert from "node:assert/strict";
import {
  concealHttpUrl,
  mergeRevealedHttp,
} from "../../src/components/automation/http-config-display.ts";
test("opaque HTTP query values are hidden without modifying the saved URL", () => {
  const url =
    "https://example.com/hook?key=httphandle:gcm1:opaque&value=visible";
  assert.equal(
    concealHttpUrl(url),
    "https://example.com/hook?key=[protected]&value=visible",
  );
  assert.equal(
    concealHttpUrl("https://example.com?key=httphandle%3Agcm1%3Aopaque"),
    "https://example.com?key=[protected]",
  );
});
test("explicit reveal preserves unsaved body, method, mappings and header edits", () => {
  const baseline = {
    url: "https://example.com?key=httphandle:gcm1:query",
    headers: [{ name: "Authorization", value: "httphandle:gcm1:header" }],
  };
  const current = {
    ...baseline,
    method: "PATCH",
    body: '{"unsaved":true}',
    mappings: [{ path: "value", name: "unsaved" }],
    headers: [...baseline.headers, { name: "X-Unsaved", value: "keep" }],
  };
  const revealed = {
    ...baseline,
    url: "https://example.com?key=plain",
    headers: [{ name: "Authorization", value: "plain-header" }],
  };
  const result = mergeRevealedHttp(current, baseline, revealed);
  assert.equal(result.url, revealed.url);
  assert.deepEqual(result.headers, [
    ...revealed.headers,
    { name: "X-Unsaved", value: "keep" },
  ]);
  assert.equal(result.method, "PATCH");
  assert.deepEqual(result.mappings, current.mappings);
  assert.equal(result.body, current.body);
});
