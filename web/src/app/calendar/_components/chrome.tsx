import Link from "next/link";
import { ChevronDown, ChevronLeft, ChevronRight, SlidersHorizontal } from "lucide-react";
import { Status } from "@/vendor/querencia/Primitives";
import {
  CALENDAR_SOURCES,
  CALENDAR_VIEWS,
  EVENT_CATEGORIES,
  SOURCE_LABELS,
  VIEW_LABELS,
  type CalendarSource,
  type EventCategory,
} from "@/lib/calendar/model";
import { calendarHref, shiftDate, type CalendarQuery } from "@/lib/calendar/url";

export function PeriodNavigation({ query, today }: { query: CalendarQuery; today: string }) {
  if (query.view === "upcoming") return null;
  return (
    <div className="cal-nav" role="group" aria-label="Move through the calendar">
      <Link className="q-button" data-variant="ghost" href={calendarHref(query, { date: shiftDate(query.view, query.date, -1), event: null, isNew: false })} prefetch={false} scroll={false} aria-label={`Previous ${query.view}`}>
        <ChevronLeft size={16} aria-hidden="true" />
      </Link>
      <Link className="q-button" href={calendarHref(query, { date: today, event: null, isNew: false })} prefetch={false} scroll={false}>
        Today
      </Link>
      <Link className="q-button" data-variant="ghost" href={calendarHref(query, { date: shiftDate(query.view, query.date, 1), event: null, isNew: false })} prefetch={false} scroll={false} aria-label={`Next ${query.view}`}>
        <ChevronRight size={16} aria-hidden="true" />
      </Link>
    </div>
  );
}

export function CalendarControls({ query }: { query: CalendarQuery }) {
  const activeFilters = query.sources.length + query.categories.length;
  return (
    <div className="cal-controls">
      <nav className="cal-views q-segments" aria-label="Calendar view">
        {CALENDAR_VIEWS.map((view) => (
          <Link
            key={view}
            href={calendarHref(query, { view, event: null, isNew: false })}
            prefetch={false}
            className="cal-view"
            aria-current={view === query.view ? "page" : undefined}
          >
            {VIEW_LABELS[view]}
          </Link>
        ))}
      </nav>
      <details className="cal-filter-details">
        <summary className="q-button">
          <SlidersHorizontal size={15} aria-hidden="true" />
          Filters
          {activeFilters > 0 ? <Status>{activeFilters} active</Status> : null}
          <ChevronDown className="cal-filter-caret" size={14} aria-hidden="true" />
        </summary>
        <div className="cal-filters">
          <FilterGroup
            label="Source"
            allLabel="All sources"
            options={CALENDAR_SOURCES.map((source) => ({ value: source, label: SOURCE_LABELS[source] }))}
            selected={query.sources}
            hrefFor={(next) => calendarHref({ ...query, sources: next as CalendarSource[], event: null, isNew: false })}
          />
          <FilterGroup
            label="Category"
            allLabel="All categories"
            options={EVENT_CATEGORIES.map((category) => ({ value: category, label: category }))}
            selected={query.categories}
            hrefFor={(next) => calendarHref({ ...query, categories: next as EventCategory[], event: null, isNew: false })}
          />
          {activeFilters > 0 ? (
            <Link className="q-button cal-clear-filters" data-variant="ghost" href={calendarHref(query, {
              categories: [], sources: [], event: null, isNew: false,
            })} scroll={false} prefetch={false}>
              Clear filters
            </Link>
          ) : null}
        </div>
      </details>
    </div>
  );
}

function FilterGroup({
  label,
  allLabel,
  options,
  selected,
  hrefFor,
}: {
  label: string;
  allLabel: string;
  options: { value: string; label: string }[];
  selected: readonly string[];
  hrefFor: (next: string[]) => string;
}) {
  const order = options.map((option) => option.value);
  const toggle = (value: string) => {
    const next = selected.includes(value)
      ? selected.filter((item) => item !== value)
      : [...selected, value];
    return order.filter((item) => next.includes(item));
  };
  return (
    <div className="cal-filter-row" role="group" aria-label={`Filter by ${label.toLowerCase()}`}>
      <span className="cal-filter-label">{label}</span>
      <div className="cal-filter-options">
        <Link
          href={hrefFor([])}
          prefetch={false}
          scroll={false}
          className="q-button cal-chip"
          data-selected={selected.length === 0 || undefined}
          aria-current={selected.length === 0 ? "true" : undefined}
        >
          {allLabel}
        </Link>
        {options.map((option) => (
          <Link
            key={option.value}
            href={hrefFor(toggle(option.value))}
            prefetch={false}
            scroll={false}
            className="q-button cal-chip"
            data-calcat={label === "Category" ? option.value : undefined}
            data-selected={selected.includes(option.value) || undefined}
          >
            {option.label}
            {selected.includes(option.value) ? <span className="sr-only"> (selected)</span> : null}
          </Link>
        ))}
      </div>
    </div>
  );
}
