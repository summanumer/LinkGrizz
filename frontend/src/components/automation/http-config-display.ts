import type { HttpConfig } from "@/lib/api/flows";
export const hasProtectedHttpValue = (value: string) =>
  /httphandle(?::|%3a)/i.test(value);
export function concealHttpUrl(url: string) {
  return url.replace(/httphandle(?::|%3a)[^&]*/gi, "[protected]");
}
/** Reveal changes credential placeholders only; edits to the unsaved step survive. */
export function mergeRevealedHttp(
  current: HttpConfig,
  baseline: HttpConfig,
  revealed: HttpConfig,
): HttpConfig {
  const values = new Map(
    baseline.headers.map((h, i) => [h.value, revealed.headers[i]?.value]),
  );
  return {
    ...current,
    url:
      current.url === baseline.url && hasProtectedHttpValue(current.url)
        ? revealed.url
        : current.url,
    headers: current.headers.map((h) =>
      hasProtectedHttpValue(h.value) && values.get(h.value) !== undefined
        ? { ...h, value: values.get(h.value)! }
        : h,
    ),
  };
}
