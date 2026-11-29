import { getAgendaForDate } from "@/lib/calendar/aggregate";
import { formatClock, formatLongDate, SOURCE_NAMES } from "@/lib/calendar/model";
import { calendarTimeZone, todayIn } from "@/lib/calendar/time";
import { getDb } from "@/lib/db";
import { listTargets } from "@/lib/lock-in/targets";
import { LockInTimer } from "./timer";
import { Workspace } from "./workspace";

export const dynamic = "force-dynamic";

export default function LockInPage() {
  const zone = calendarTimeZone();
  const today = todayIn(zone);
  const entries = getAgendaForDate(today, { zone }).slice(0, 5).map((item) => ({
    id: item.id,
    title: item.title,
    time: item.time ? formatClock(item.time) : item.allDay ? "All day" : "Anytime",
    detail: SOURCE_NAMES[item.source] + (item.done ? " · Done" : ""),
    href: item.href,
  }));

  return (
    <Workspace dateLabel={formatLongDate(today)} entries={entries}>
      <LockInTimer targets={listTargets(getDb())} timeZone={zone} />
    </Workspace>
  );
}
