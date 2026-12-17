export type AgendaEntry = {
  readonly id: string;
  readonly kind: "event" | "log";
  readonly title: string;
  readonly detail: string;
  readonly href: string;
  readonly time: string | null;
  readonly timeLabel: string;
};

export function agendaRows(entries: readonly AgendaEntry[], now: string) {
  const sorted = [...entries].sort((a, b) => {
    if (a.time === b.time) return 0;
    if (!a.time) return -1;
    if (!b.time) return 1;
    return a.time.localeCompare(b.time);
  });
  const upcoming = sorted.findIndex((entry) => entry.time !== null && entry.time > now);
  const hasEarlier = sorted.some((entry) => entry.time !== null && entry.time <= now);
  return { sorted, nowBefore: hasEarlier ? upcoming : -1 };
}
