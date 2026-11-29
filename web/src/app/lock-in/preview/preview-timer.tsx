"use client";

import { useEffect, useState } from "react";
import { changeClock, DEFAULT_POMODORO, roomPhase, startClock } from "@/lib/lock-in/clock";
import type { LockInCommand } from "@/lib/lock-in/commands";
import type { Session } from "@/lib/lock-in/sessions";
import type { TargetOption } from "@/lib/lock-in/target-types";
import { SessionDesk } from "../session-desk";

const targets: TargetOption[] = [
  { id: 1, type: "tasks", title: "Read the design notes", href: "#schedule" },
  { id: 2, type: "projects", title: "Prototype review", href: "#schedule" },
];

const sampleSessions: Session[] = [
  { label: "Layout pass", minutes: 50, date: "2026-11-29T15:00:00Z" },
  { label: "Read and annotate", minutes: 25, date: "2026-11-28T11:30:00Z" },
].map(({ label, minutes, date }) => {
  const endedMs = Date.parse(date);
  const focusMs = minutes * 60_000;
  return {
    id: date, label, config: { ...DEFAULT_POMODORO, focusMs, rounds: 1 },
    clock: startClock(endedMs - focusMs), endedMs, outcome: "saved", focusMs, logId: null,
  };
});

export function PreviewTimer() {
  const [session, setSession] = useState<Session | null>(null);
  const [recent, setRecent] = useState(sampleSessions);
  const [now, setNow] = useState(0);
  const [notice, setNotice] = useState("");
  const running = session !== null && session.clock.pausedAtMs === null;

  useEffect(() => {
    if (!running) return;
    const tick = window.setInterval(() => setNow(Date.now()), 250);
    return () => window.clearInterval(tick);
  }, [running]);

  async function command(input: LockInCommand) {
    const timestamp = Date.now();
    setNow(timestamp);
    setNotice("");
    if (input.command === "start") {
      setSession({
        id: input.id, label: input.label.trim(), config: input.config,
        clock: startClock(timestamp), endedMs: null, outcome: null, focusMs: null, logId: null,
        ...(input.target ? { target: input.target } : {}),
      });
      return true;
    }
    if (!session || input.id !== session.id) return false;
    if (input.command === "pause" || input.command === "resume") {
      if (roomPhase(session.config, session.clock, timestamp).phase === "complete") return false;
      setSession({ ...session, clock: changeClock(session.config, session.clock, input.command, input.revision, timestamp) });
      return true;
    }
    const phase = roomPhase(session.config, session.clock, timestamp);
    const focusMs = phase.round * session.config.focusMs - (phase.phase === "focus" ? phase.remainingMs : 0);
    const finished: Session = {
      ...session, endedMs: timestamp, outcome: input.command === "save" ? "saved" : "discarded", focusMs,
    };
    setRecent((current) => [finished, ...current].slice(0, 20));
    setSession(null);
    setNotice(input.command === "save" ? "Session added to preview history." : "Sample session discarded.");
    return true;
  }

  return (
    <SessionDesk preview ready timeZone="UTC" targets={targets} session={session} recent={recent}
      now={now} notice={notice} onCommand={command} />
  );
}
