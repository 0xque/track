import Link from "next/link";
import { ArrowUpRight, CalendarDays, Users } from "lucide-react";
import type { ReactNode } from "react";
import { Empty, Status, Surface } from "@/vendor/querencia/Primitives";

export type ScheduleEntry = {
  id: string;
  title: string;
  time: string;
  detail: string;
  href?: string;
};

export function Workspace({
  dateLabel, entries, preview = false, children,
}: {
  dateLabel: string;
  entries: ScheduleEntry[];
  preview?: boolean;
  children: ReactNode;
}) {
  return (
    <main className="tk-page focus-workspace" id="main" tabIndex={-1}>
      <header className="focus-heading">
        <div>
          <p className="focus-meta">{dateLabel}</p>
          <h1>Lock in</h1>
          <p>{preview ? "Sample data. Timer changes reset when you leave." : "Start a focus session and pick up where you left off."}</p>
        </div>
        {preview ? <Status kind="warning">Sample workspace</Status> : (
          <Link href="/lock-in/preview" prefetch={false} className="focus-link">Preview with sample data <ArrowUpRight size={15} aria-hidden="true" /></Link>
        )}
      </header>
      <div className="focus-columns">
        <div className="focus-stack">{children}</div>
        <aside className="focus-stack" aria-label="Focus planning">
          <div id="schedule" tabIndex={-1}>
            <Surface heading="h2" title="Today’s schedule" actions={<CalendarDays size={18} aria-hidden="true" />}>
              {entries.length ? (
                <ol className="focus-rows focus-schedule">
                  {entries.map((entry) => (
                    <li key={entry.id}>
                      <span className="focus-meta">{entry.time}</span>
                      <div>
                        {entry.href ? <Link href={entry.href}>{entry.title}</Link> : <strong>{entry.title}</strong>}
                        <small>{entry.detail}</small>
                      </div>
                    </li>
                  ))}
                </ol>
              ) : <Empty title="A clear schedule" description="Nothing is scheduled for today." />}
              {!preview && <Link href="/calendar?view=day" className="focus-link">Open calendar <ArrowUpRight size={15} aria-hidden="true" /></Link>}
            </Surface>
          </div>
          <div id="rooms" tabIndex={-1}>
            <Surface heading="h2" title={preview ? "Sample rooms" : "Focus rooms"} actions={<Users size={18} aria-hidden="true" />}>
              {preview ? (
                <ul className="focus-rows focus-rooms">
                  <li><div><strong>Quiet library</strong><small>3 participants</small></div><Status kind="success">Focusing</Status></li>
                  <li><div><strong>Study table</strong><small>2 participants</small></div><Status>Waiting</Status></li>
                </ul>
              ) : <p>Shared timers and ready checks are available in the separate Track Social client.</p>}
            </Surface>
          </div>
        </aside>
      </div>
    </main>
  );
}
