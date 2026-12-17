import { getCalendarItems } from "@/lib/calendar/aggregate";
import { formatClock } from "@/lib/calendar/model";
import { todayIn } from "@/lib/calendar/time";
import type { Row } from "@/lib/crud";
import { clockTime } from "@/lib/dates";
import { timelineToday } from "@/lib/queries";
import type { AgendaEntry } from "./agenda-rows";

export function priorityRows(priorities: readonly Row[], due: readonly Row[]) {
  const ranked = new Set(priorities.map((task) => task.id));
  return [...priorities, ...due.filter((task) => !ranked.has(task.id)).slice(0, 6)];
}

export function todayAgenda(today: string, now: Date) {
  const zone = process.env.TRACK_TZ ?? "UTC";
  const events = getCalendarItems(today, today, { sources: ["event"] }, { zone, now });
  const entries: AgendaEntry[] = events.map((event) => {
    const continues = event.date !== today;
    const time = event.allDay || continues ? null : event.time;
    return {
      id: event.id,
      kind: "event",
      title: event.title,
      detail: event.detail || "Event",
      href: event.href,
      time,
      timeLabel: time ? formatClock(time) : event.allDay ? "All day" : continues ? "Continues" : "Anytime",
    };
  });
  for (const [index, item] of timelineToday({ date: today, sessionsOnly: true }).entries()) {
    const instant = new Date(item.createdAt.replace(" ", "T") + "Z");
    const time = Number.isFinite(+instant) && todayIn(zone, instant) === today
      ? clockTime(item.createdAt) || null
      : null;
    entries.push({
      id: `log-${index}`,
      kind: "log",
      title: item.text,
      detail: item.kind,
      href: item.kind === "Study" ? "/study" : "/focus",
      time,
      timeLabel: time ? formatClock(time) : "Logged",
    });
  }
  const nowTime = new Intl.DateTimeFormat("en-GB", {
    timeZone: zone,
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  }).format(now);
  return { entries, nowTime };
}
