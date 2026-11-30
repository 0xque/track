import Link from "next/link";
import { Plus } from "lucide-react";
import type { ReactNode } from "react";
import { Empty, Surface } from "@/vendor/querencia/Primitives";
import { calendarHref, type CalendarQuery } from "@/lib/calendar/url";
import { formatLongDate, formatShortDate, type CalendarItem } from "@/lib/calendar/model";
import { ItemRow } from "./item-row";

/** Items for one day, with an add link that opens the editor on that date. */
export function DayAgenda({
  date,
  items,
  query,
  navigation,
  selected = false,
}: {
  date: string;
  items: CalendarItem[];
  query: CalendarQuery;
  navigation?: ReactNode;
  selected?: boolean;
}) {
  const title = formatLongDate(date);
  return (
    <div className="cal-agenda" role="region" aria-label={`Agenda for ${title}`}>
      <Surface title={title} description={selected ? "Selected day" : undefined} heading="h2" actions={navigation}>
        {items.length ? (
          <ul className="cal-list">
            {items.map((item) => (
              <ItemRow key={item.id} item={item} query={query} />
            ))}
          </ul>
        ) : (
          <Empty
            title={query.categories.length || query.sources.length ? "No matching items" : "Nothing on this day"}
            description={query.categories.length || query.sources.length ? "Change the filters to see more." : undefined}
          />
        )}
        <Link
          href={calendarHref(query, { date, isNew: true, event: null })}
          prefetch={false}
          className="q-button cal-add-day"
          data-variant="ghost"
        >
          <Plus size={15} aria-hidden="true" /> Add to this day
        </Link>
      </Surface>
    </div>
  );
}

/** Seven day columns for the week view. Columns stack on narrow screens. */
export function WeekColumns({
  days,
  query,
}: {
  days: { date: string; items: CalendarItem[]; isToday: boolean }[];
  query: CalendarQuery;
}) {
  return (
    <div className="cal-week" role="list" aria-label="Week">
      {days.map((day) => (
        <section
          key={day.date}
          role="listitem"
          className="cal-week-day"
          data-today={day.isToday || undefined}
          aria-label={formatLongDate(day.date)}
        >
          <header className="cal-week-head">
            <Link href={calendarHref(query, { view: "day", date: day.date, event: null, isNew: false })} prefetch={false}>
              {formatShortDate(day.date)}
            </Link>
            <span>{formatLongDate(day.date).split(",")[0]}</span>
          </header>
          {day.items.length ? (
            <ul className="cal-list">
              {day.items.map((item) => (
                <ItemRow key={`${day.date}-${item.id}`} item={item} query={query} />
              ))}
            </ul>
          ) : (
            <p className="cal-week-empty">Free</p>
          )}
        </section>
      ))}
    </div>
  );
}

/** Upcoming items grouped by day. */
export function UpcomingList({
  groups,
  query,
}: {
  groups: { date: string; items: CalendarItem[] }[];
  query: CalendarQuery;
}) {
  if (!groups.length) {
    return <Empty title="Nothing scheduled in the next 30 days"
      description={query.categories.length || query.sources.length ? "Change the filters to see more." : undefined} />;
  }
  return (
    <div className="cal-upcoming">
      {groups.map((group) => (
        <section key={group.date} className="cal-upcoming-day" aria-labelledby={`up-${group.date}`}>
          <h3 id={`up-${group.date}`}>{formatLongDate(group.date)}</h3>
          <ul className="cal-list">
            {group.items.map((item) => (
              <ItemRow key={item.id} item={item} query={query} />
            ))}
          </ul>
        </section>
      ))}
    </div>
  );
}
