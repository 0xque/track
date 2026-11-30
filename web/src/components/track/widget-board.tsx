"use client";

import { ArrowDown, ArrowUp, ChevronDown, Eye, EyeOff, SlidersHorizontal } from "lucide-react";
import { useEffect, useState, type ReactNode } from "react";
import { Button, Empty } from "@/vendor/querencia/Primitives";

export type WidgetSpec = {
  id: string;
  title: string;
  wide?: boolean;
  content: ReactNode;
};

export type LayoutPreset = {
  id: string;
  label: string;
  order: string[];
  hidden: string[];
};

type Layout = { order: string[]; hidden: string[] };

const STORAGE_KEY = "track.home.layout";

function reconcile(layout: Layout, ids: string[]): Layout {
  const known = [...new Set(layout.order.filter((id) => ids.includes(id)))];
  // A widget the saved layout has never seen goes where the defaults put it,
  // not at the bottom: after its default predecessor, or first if it has none.
  const order = [...known];
  ids.forEach((id, index) => {
    if (known.includes(id)) return;
    const before = ids.slice(0, index).reverse().find((candidate) => order.includes(candidate));
    order.splice(before === undefined ? 0 : order.indexOf(before) + 1, 0, id);
  });
  return { order, hidden: layout.hidden.filter((id) => ids.includes(id)) };
}

function readLayout(ids: string[]): Layout | null {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as Partial<Layout>;
    if (!Array.isArray(parsed.order) || !Array.isArray(parsed.hidden)) return null;
    return reconcile(
      {
        order: parsed.order.map(String),
        hidden: parsed.hidden.map(String),
      },
      ids,
    );
  } catch {
    return null;
  }
}

/** Home widgets you can hide, reorder, and switch between saved layouts. The choice lives in this browser. */
export function WidgetBoard({
  widgets,
  presets,
}: {
  widgets: WidgetSpec[];
  presets: LayoutPreset[];
}) {
  const ids = widgets.map((w) => w.id);
  const [layout, setLayout] = useState<Layout>({ order: ids, hidden: [] });
  const [open, setOpen] = useState(false);
  const [editing, setEditing] = useState(false);
  const [dragId, setDragId] = useState<string | null>(null);

  useEffect(() => {
    const stored = readLayout(ids);
    // eslint-disable-next-line react-hooks/set-state-in-effect -- one-time sync from browser storage after hydration
    if (stored) setLayout(stored);
    // eslint-disable-next-line react-hooks/exhaustive-deps -- ids are stable for a given page build
  }, []);

  const apply = (next: Layout) => {
    const clean = reconcile(next, ids);
    setLayout(clean);
    try {
      window.localStorage.setItem(STORAGE_KEY, JSON.stringify(clean));
    } catch {
      /* Layout still applies for this visit. */
    }
  };

  const byId = new Map(widgets.map((w) => [w.id, w]));
  const move = (id: string, delta: -1 | 1) => {
    const order = [...layout.order];
    const from = order.indexOf(id);
    const to = from + delta;
    if (from < 0 || to < 0 || to >= order.length) return;
    [order[from], order[to]] = [order[to], order[from]];
    apply({ ...layout, order });
  };
  const moveTo = (id: string, target: string) => {
    if (id === target) return;
    const order = layout.order.filter((x) => x !== id);
    const at = order.indexOf(target);
    if (at < 0) return;
    order.splice(at, 0, id);
    apply({ ...layout, order });
  };
  const toggle = (id: string) =>
    apply({
      ...layout,
      hidden: layout.hidden.includes(id)
        ? layout.hidden.filter((h) => h !== id)
        : [...layout.hidden, id],
    });

  const visible = layout.order.filter((id) => !layout.hidden.includes(id));

  return (
    <details className="overview-details" onToggle={(event) => setOpen(event.currentTarget.open)}>
      <summary>Details <ChevronDown size={16} aria-hidden="true" /></summary>
      {open && (
        <div className="overview-details-body">
          <div className="overview-customize">
            <Button variant="ghost" aria-expanded={editing} aria-controls="overview-layout-controls"
              onClick={() => setEditing((value) => !value)}>
              <SlidersHorizontal size={16} aria-hidden="true" />
              {editing ? "Done" : "Customize"}
            </Button>
          </div>
          <div id="overview-layout-controls" hidden={!editing}>
            {editing && (
              <>
                <p>Choose which widgets appear in Details and in what order.</p>
                <div className="tk-presets" role="group" aria-label="Layouts">
                  {presets.map((preset) => (
                    <Button key={preset.id} size="sm" onClick={() => apply(preset)}>
                      {preset.label}
                    </Button>
                  ))}
                </div>
                <ul className="overview-widget-list" aria-label="Widget order and visibility">
                  {layout.order.map((id, index) => {
                    const widget = byId.get(id);
                    if (!widget) return null;
                    const hidden = layout.hidden.includes(id);
                    return (
                      <li key={id} className="overview-widget-setting"
                        draggable onDragStart={(event) => {
                          event.dataTransfer.effectAllowed = "move";
                          event.dataTransfer.setData("text/plain", id);
                          setDragId(id);
                        }}
                        onDragOver={(event) => {
                          if (dragId) event.preventDefault();
                        }}
                        onDrop={(event) => {
                          if (!dragId) return;
                          event.preventDefault();
                          moveTo(dragId, id);
                          setDragId(null);
                        }}
                        onDragEnd={() => setDragId(null)}>
                        <span>{widget.title}</span>
                        <div className="overview-widget-tools">
                          <Button variant="ghost" size="sm" aria-label={`Move ${widget.title} earlier`}
                            aria-disabled={index === 0} onClick={() => move(id, -1)}>
                            <ArrowUp size={16} aria-hidden="true" />
                          </Button>
                          <Button variant="ghost" size="sm" aria-label={`Move ${widget.title} later`}
                            aria-disabled={index === layout.order.length - 1} onClick={() => move(id, 1)}>
                            <ArrowDown size={16} aria-hidden="true" />
                          </Button>
                          <Button variant="ghost" size="sm" aria-label={`Show ${widget.title}`}
                            aria-pressed={!hidden} onClick={() => toggle(id)}>
                            {hidden ? <EyeOff size={16} aria-hidden="true" /> : <Eye size={16} aria-hidden="true" />}
                          </Button>
                        </div>
                      </li>
                    );
                  })}
                </ul>
              </>
            )}
          </div>
          {!editing && (visible.length ? (
            <div aria-label="Dashboard widgets" className="overview-widget-list">
              {visible.map((id) => {
                const widget = byId.get(id);
                return widget && <WidgetDetails key={id} widget={widget} />;
              })}
            </div>
          ) : <Empty title="All widgets are hidden" description="Use Customize to show a widget." />)}
        </div>
      )}
    </details>
  );
}

function WidgetDetails({ widget }: { readonly widget: WidgetSpec }) {
  const [open, setOpen] = useState(false);
  return (
    <details className="overview-widget" onToggle={(event) => setOpen(event.currentTarget.open)}>
      <summary>{widget.title} <ChevronDown size={14} aria-hidden="true" /></summary>
      {open && <div className="overview-widget-content">{widget.content}</div>}
    </details>
  );
}
