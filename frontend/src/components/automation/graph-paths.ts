import type { BotNode } from "@/lib/api/flows";
export function outgoing(node: BotNode): string[] {
  return node.type === "end"
    ? []
    : node.type === "http_request"
      ? [
          node.httpRequest?.successNodeKey ?? "",
          node.httpRequest?.failureNodeKey ?? "",
        ]
      : [
          node.nextNodeKey,
          ...(node.type === "ask_buttons"
            ? (node.buttons?.choices.map((b) => b.nextNodeKey) ?? [])
            : []),
        ];
}
export function disconnect(node: BotNode, removed: Set<string>): BotNode {
  return {
    ...node,
    ...(node.httpRequest
      ? {
          httpRequest: {
            ...node.httpRequest,
            successNodeKey: removed.has(node.httpRequest.successNodeKey)
              ? ""
              : node.httpRequest.successNodeKey,
            failureNodeKey: removed.has(node.httpRequest.failureNodeKey)
              ? ""
              : node.httpRequest.failureNodeKey,
          },
        }
      : {}),
    nextNodeKey: removed.has(node.nextNodeKey) ? "" : node.nextNodeKey,
    ...(node.buttons
      ? {
          buttons: {
            ...node.buttons,
            choices: node.buttons.choices.map((b) => ({
              ...b,
              nextNodeKey: removed.has(b.nextNodeKey) ? "" : b.nextNodeKey,
            })),
          },
        }
      : {}),
  };
}
/** Definite variables: intersection of every path reaching a selected step, never a union. */
export function availableVariables(
  nodes: BotNode[],
  selected: string,
): Set<string> {
  const byKey = new Map(nodes.map((n) => [n.key, n])),
    colors = new Map<string, number>(),
    ordered: BotNode[] = [];
  let cyclic = false;
  function visit(key: string) {
    const node = byKey.get(key);
    if (!node) return;
    if (colors.get(key) === 1) {
      cyclic = true;
      return;
    }
    if (colors.get(key) === 2) return;
    colors.set(key, 1);
    outgoing(node).forEach(visit);
    colors.set(key, 2);
    ordered.push(node);
  }
  const start = nodes.find((n) => n.type === "start");
  if (!start) return new Set();
  visit(start.key);
  if (cyclic) return new Set();
  const before = new Map<string, Set<string>>();
  ordered.reverse().forEach((n) => {
    const after = new Set(before.get(n.key) ?? []);
    if (n.type === "ask_question" && n.question?.variable)
      after.add(n.question.variable);
    outgoing(n).forEach((key, edge) => {
      const edgeValues = new Set(after);
      if (n.type === "http_request" && edge === 0)
        n.httpRequest?.mappings
          .filter((m) => m.target === "variable")
          .forEach((m) => edgeValues.add(m.name));
      if (before.has(key))
        before.set(
          key,
          new Set([...before.get(key)!].filter((v) => edgeValues.has(v))),
        );
      else before.set(key, edgeValues);
    });
  });
  return before.get(selected) ?? new Set();
}
