import test from "node:test";
import assert from "node:assert/strict";
import {
  availableVariables,
  outgoing,
  disconnect,
} from "../../src/components/automation/graph-paths.ts";
const node = (key, type, nextNodeKey = "", extra = {}) => ({
  key,
  type,
  nextNodeKey,
  text: "",
  x: 0,
  y: 0,
  ...extra,
});
const graph = [
  node("start", "start", "http"),
  node("http", "http_request", "", {
    httpRequest: {
      mappings: [{ path: "coupon.code", target: "variable", name: "coupon" }],
      successNodeKey: "ok",
      failureNodeKey: "fail",
    },
  }),
  node("ok", "send_message", "end"),
  node("fail", "send_message", "end"),
  node("end", "end"),
];
test("HTTP variables exist on success only and disappear at a merge", () => {
  assert.deepEqual(outgoing(graph[1]), ["ok", "fail"]);
  assert.deepEqual([...availableVariables(graph, "ok")], ["coupon"]);
  assert.deepEqual([...availableVariables(graph, "fail")], []);
  assert.deepEqual([...availableVariables(graph, "end")], []);
});
test("deleting a destination disconnects both HTTP branches independently", () => {
  const edited = disconnect(graph[1], new Set(["ok"]));
  assert.equal(edited.httpRequest.successNodeKey, "");
  assert.equal(edited.httpRequest.failureNodeKey, "fail");
});
