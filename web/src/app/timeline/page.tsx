import { ArrowUpRight } from "lucide-react";
import Link from "next/link";
import { ContextRail } from "@/components/track/context-rail";
import { Page } from "@/components/track/page";
import { addDays, isoDate, todayStr } from "@/lib/dates";
import { TIMELINE_CATEGORIES, getTimeline } from "@/lib/timeline";
import { groupTimelineByDay } from "@/lib/timeline/group-by-day";
import { Button, Empty, Select, TextField } from "@/vendor/querencia/Primitives";
import "@/styles/timeline.css";

export const dynamic = "force-dynamic";

type Params = Promise<Record<string, string | string[] | undefined>>;
const one = (v: string | string[] | undefined) => (Array.isArray(v) ? v[0] : v) ?? "";
const categories = [{ value: "", label: "All categories" }, ...TIMELINE_CATEGORIES.map((value) => ({ value, label: value }))];
const shortDate = new Intl.DateTimeFormat("en", { month: "short", day: "numeric", timeZone: "UTC" });
const fullDate = new Intl.DateTimeFormat("en", { month: "short", day: "numeric", year: "numeric", timeZone: "UTC" });
const groupDate = new Intl.DateTimeFormat("en", { weekday: "long", month: "long", day: "numeric", year: "numeric", timeZone: "UTC" });
const formatDate = (formatter: Intl.DateTimeFormat, date: string) => formatter.format(new Date(`${date}T00:00:00Z`));
const eventCount = (n: number) => `${n} ${n === 1 ? "event" : "events"}`;
const anchor = (date: string) => `timeline-day-${date}`;

export default async function TimelinePage({ searchParams }: { searchParams: Params }) {
  const p = await searchParams;
  const today = todayStr();
  const to = isoDate(one(p.to)) ? one(p.to) : today;
  const proposedFrom = isoDate(one(p.from)) ? one(p.from) : addDays(to, -29);
  const from = isoDate(proposedFrom) ? proposedFrom : to;
  const q = one(p.q).slice(0, 80);
  const cat = TIMELINE_CATEGORIES.find((c) => c === one(p.cat));
  const { events, truncated } = getTimeline({ from, to, q, categories: cat ? [cat] : undefined });
  // Invalid legacy source dates should not make the full timeline unrenderable.
  const days = groupTimelineByDay(events.filter((event) => isoDate(event.date)));
  const displayedCount = days.reduce((total, day) => total + day.items.length, 0);
  const dateRange = from.slice(0, 4) === to.slice(0, 4) ? shortDate : fullDate;

  return (
    <Page kicker="Personal" title="Life timeline" lede="A history of what you recorded across Track.">
      <div className="tl-workspace">
        <form className="tl-filter" action="/timeline" method="get" role="search" aria-label="Filter timeline">
          <TextField label="From" type="date" name="from" defaultValue={from} />
          <TextField label="To" type="date" name="to" defaultValue={to} />
          <Select label="Category" name="cat" defaultValue={cat ?? ""} options={categories} />
          <TextField label="Search" type="search" name="q" defaultValue={q} placeholder="Search events" maxLength={80} />
          <Button type="submit">Apply filters</Button>
        </form>
        <section aria-labelledby="timeline-results">
          <header className="tl-results-heading">
            <div>
              <p className="tl-kicker">Recorded history</p>
              <h2 id="timeline-results">{eventCount(displayedCount)}</h2>
            </div>
            <p className="tl-range">
              <time dateTime={from}>{formatDate(dateRange, from)}</time> to <time dateTime={to}>{formatDate(dateRange, to)}</time>
            </p>
          </header>
          {truncated ? <p className="tl-notice">Only the newest records in this range are shown. Narrow the dates to see older records.</p> : null}
          {days.length === 0 ? (
            <div className="tl-empty">
              <Empty title="Nothing recorded in this range" description="Change the dates, category, or search terms to try again." />
              {(q || cat || from !== addDays(today, -29) || to !== today) ? (
                <Link href="/timeline" className="q-button" data-variant="ghost">Reset filters</Link>
              ) : null}
            </div>
          ) : (
            <div className="tl-result-grid">
              <div className="tl-rail-slot">
                <ContextRail
                  label="Jump to day"
                  summary={`${days.length} ${days.length === 1 ? "day" : "days"}`}
                  entries={days.map(({ date, items }) => ({
                    target: anchor(date),
                    label: formatDate(dateRange, date),
                    detail: String(items.length),
                    description: `${formatDate(fullDate, date)}, ${eventCount(items.length)}`,
                  }))}
                />
              </div>
              <ol className="tl-days">
                {days.map(({ date, items }) => (
                  <li key={date}>
                    <section id={anchor(date)} className="tl-day" tabIndex={-1} aria-labelledby={`${anchor(date)}-title`}>
                      <h3 id={`${anchor(date)}-title`}><time dateTime={date}>{formatDate(groupDate, date)}</time></h3>
                      <ul className="tl-events">
                        {items.map((event) => (
                          <li key={event.id}>
                            <Link href={event.href} className="tl-event" prefetch={false}>
                              <span className="tl-event-category">{event.category}</span>
                              <span>{event.title}</span>
                              <ArrowUpRight size={15} strokeWidth={1.6} aria-hidden="true" />
                            </Link>
                          </li>
                        ))}
                      </ul>
                    </section>
                  </li>
                ))}
              </ol>
            </div>
          )}
        </section>
      </div>
    </Page>
  );
}
