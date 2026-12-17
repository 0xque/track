import assert from "node:assert/strict";
import { test } from "node:test";
import type { TimelineEvent } from "./index";
import { groupTimelineByDay } from "./group-by-day";

function event(id: string, date: string): TimelineEvent {
  return { id, date, category: "Focus", title: id, href: "/focus" };
}

test("an empty filtered timeline has no index days", () => {
  assert.deepEqual(groupTimelineByDay([]), []);
});

test("shares stable day buckets for the rail and the event list", () => {
  const a = event("focus:100", "2026-11-30");
  const b = event("focus:101", "2026-11-30");
  const c = event("focus:98", "2026-11-28");
  const d = event("focus:01", "2025-11-28");
  assert.deepEqual(groupTimelineByDay(Object.freeze([a, b, c, d])), [
    { date: a.date, items: [a, b] },
    { date: c.date, items: [c] },
    { date: d.date, items: [d] },
  ]);
});
