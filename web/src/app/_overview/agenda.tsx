"use client";

import Link from "next/link";
import { Fragment, useState } from "react";
import { Empty, Segmented } from "@/vendor/querencia/Primitives";
import { formatClock } from "@/lib/calendar/model";
import { agendaRows, type AgendaEntry } from "./agenda-rows";

const filters = [
  { value: "all", label: "All" },
  { value: "event", label: "Events" },
  { value: "log", label: "Logs" },
] as const;

export function Agenda({
  entries,
  nowTime,
  today,
}: {
  readonly entries: readonly AgendaEntry[];
  readonly nowTime: string;
  readonly today: string;
}) {
  const [filter, setFilter] = useState<(typeof filters)[number]["value"]>("all");
  const { sorted, nowBefore } = agendaRows(
    filter === "all" ? entries : entries.filter((entry) => entry.kind === filter),
    nowTime,
  );
  return (
    <section className="overview-agenda" aria-labelledby="overview-agenda-heading">
      <div className="overview-section-head">
        <h2 id="overview-agenda-heading">Agenda</h2>
        <Link href={`/calendar?view=day&date=${today}`}>Calendar</Link>
      </div>
      {entries.length > 0 && (
        <div className="overview-agenda-filter">
          <Segmented label="Filter today’s agenda" value={filter} options={filters} onChange={setFilter} />
        </div>
      )}
      {sorted.length > 0 ? (
        <ol role="list" className="overview-agenda-rows">
          {sorted.map((entry, index) => (
            <Fragment key={entry.id}>
              {index === nowBefore && (
                <li className="overview-now">
                  <time dateTime={nowTime}>{formatClock(nowTime)}</time>
                  <span>Now</span>
                </li>
              )}
              <li>
                {entry.time
                  ? <time dateTime={entry.time}>{entry.timeLabel}</time>
                  : <span className="overview-agenda-time">{entry.timeLabel}</span>}
                <div>
                  <Link href={entry.href}>{entry.title}</Link>
                  <small>{entry.detail}</small>
                </div>
              </li>
            </Fragment>
          ))}
        </ol>
      ) : (
        <Empty title={
          filter === "event" ? "No events today"
            : filter === "log" ? "No study or focus logged today"
              : "Nothing on the agenda today"
        } />
      )}
    </section>
  );
}
