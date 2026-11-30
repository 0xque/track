import type { TimelineEvent } from "./index";

export type TimelineDay = {
  date: string;
  items: TimelineEvent[];
};

/** Keep the incoming (filtered) event order and count records only once. */
export function groupTimelineByDay(events: readonly TimelineEvent[]): TimelineDay[] {
  const days = new Map<string, TimelineDay>();
  for (const event of events) {
    const day = days.get(event.date);
    if (day) day.items.push(event);
    else days.set(event.date, { date: event.date, items: [event] });
  }
  return [...days.values()];
}
