"use client";

import { ArrowDown, ArrowUp, Eye, EyeOff, SlidersHorizontal } from "lucide-react";
import { useEffect, useState, type ReactNode } from "react";
import { Button, Empty, Surface } from "@/vendor/querencia/Primitives";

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
  const known = layout.order.filter((id) => ids.includes(id));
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
  const visible = layout.order.filter((id) => !layout.hidden.includes(id));
  const move = (id: string, delta: -1 | 1) => {
    const order = [...layout.order];
    const visibleIndex = visible.indexOf(id);
    const neighbor = visible[visibleIndex + delta];
    if (visibleIndex < 0 || !neighbor) return;
    const from = order.indexOf(id);
    const to = order.indexOf(neighbor);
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

  return (
    <section id="today-widgets" tabIndex={-1} aria-labelledby="today-widgets-title" className="tk-board today-board">
      <div className="tk-board-bar today-board-bar">
        <div>
          <h2 id="today-widgets-title">Your widgets</h2>
          <p>{editing ? "Reorder or hide widgets. Changes save on this browser." : "Keep the information you reach for most in view."}</p>
        </div>
        <Button
          variant={editing ? "primary" : "secondary"}
          aria-pressed={editing}
          onClick={() => setEditing((value) => !value)}
        >
          <SlidersHorizontal size={15} strokeWidth={1.6} aria-hidden="true" />
          {editing ? "Done" : "Customize"}
        </Button>
      </div>

      {editing ? (
        <div className="today-layout" role="group" aria-label="Apply a layout preset">
          <span>Apply a layout</span>
          <div className="today-layout-actions">
            {presets.map((preset) => (
              <Button key={preset.id} size="sm"
                onClick={() => apply({ order: preset.order, hidden: preset.hidden })}>
                {preset.label}
              </Button>
            ))}
          </div>
        </div>
      ) : null}

      {editing && layout.hidden.length > 0 ? (
        <div className="today-layout" role="group" aria-label="Hidden widgets">
          <span>Show a hidden widget</span>
          <div className="today-layout-actions">
            {layout.hidden.map((id) => (
              <Button key={id} size="sm" variant="ghost" onClick={() => toggle(id)}
                aria-label={`Show ${byId.get(id)?.title ?? id}`}>
                <Eye size={14} strokeWidth={1.6} aria-hidden="true" /> {byId.get(id)?.title}
              </Button>
            ))}
          </div>
        </div>
      ) : null}

      {visible.length === 0 ? <Empty title="No widgets visible"
        description={editing ? "Pick a preset or restore a widget above." : "Customize your layout to restore a widget."} /> : null}

      <div className="tk-widgets">
        {visible.map((id, index) => {
          const widget = byId.get(id);
          if (!widget) return null;
          return (
            <article
              key={id}
              className="today-widget"
              data-wide={widget.wide || undefined}
              data-editing={editing || undefined}
              data-dragging={dragId === id || undefined}
              draggable={editing || undefined}
              onDragStart={(e) => {
                if (!editing) return;
                e.dataTransfer.effectAllowed = "move";
                e.dataTransfer.setData("text/plain", id);
                setDragId(id);
              }}
              onDragOver={(e) => {
                if (editing && dragId) e.preventDefault();
              }}
              onDrop={(e) => {
                if (!editing || !dragId) return;
                e.preventDefault();
                moveTo(dragId, id);
                setDragId(null);
              }}
              onDragEnd={() => setDragId(null)}
            >
              <Surface title={widget.title} heading="h3" actions={editing ? (
                  <div className="today-widget-actions">
                    <Button
                      size="sm" variant="ghost"
                      aria-label={`Move ${widget.title} earlier`}
                      disabled={index === 0}
                      onClick={() => move(id, -1)}
                    >
                      <ArrowUp size={15} strokeWidth={1.5} aria-hidden="true" />
                    </Button>
                    <Button
                      size="sm" variant="ghost"
                      aria-label={`Move ${widget.title} later`}
                      disabled={index === visible.length - 1}
                      onClick={() => move(id, 1)}
                    >
                      <ArrowDown size={15} strokeWidth={1.5} aria-hidden="true" />
                    </Button>
                    <Button
                      size="sm" variant="ghost"
                      aria-label={`Hide ${widget.title}`}
                      onClick={() => toggle(id)}
                    >
                      <EyeOff size={15} strokeWidth={1.5} aria-hidden="true" />
                    </Button>
                  </div>
                ) : null}>
                <div className="today-widget-content">{widget.content}</div>
              </Surface>
            </article>
          );
        })}
      </div>
    </section>
  );
}
