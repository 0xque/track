"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { ArrowUpRight, History, Pause, Play, SlidersHorizontal } from "lucide-react";
import { Button, Empty, Select, Status, Surface, TextField } from "@/vendor/querencia/Primitives";
import { DEFAULT_POMODORO, roomPhase, type Phase, type PomodoroConfig } from "@/lib/lock-in/clock";
import type { LockInCommand } from "@/lib/lock-in/commands";
import { FOCUS_PROFILES, validCustomConfig } from "@/lib/lock-in/profiles";
import type { Session } from "@/lib/lock-in/sessions";
import type { TargetOption } from "@/lib/lock-in/target-types";
import { PhaseAlerts, ZenMode } from "./zen";

const phaseLabels: Record<Phase, string> = {
  waiting: "Waiting",
  focus: "Focusing",
  short_break: "Short break",
  long_break: "Long break",
  complete: "Finished",
};
const MINUTE = 60_000;
const customFields = [
  { key: "focusMs", label: "Focus minutes", max: 180, scale: MINUTE },
  { key: "shortBreakMs", label: "Short break minutes", max: 60, scale: MINUTE },
  { key: "longBreakMs", label: "Long break minutes", max: 120, scale: MINUTE },
  { key: "rounds", label: "Rounds", max: 24, scale: 1 },
  { key: "longBreakEvery", label: "Long break every N rounds", max: 24, scale: 1 },
] satisfies { key: keyof Omit<PomodoroConfig, "mode">; label: string; max: number; scale: number }[];

function display(ms: number) {
  const seconds = Math.max(0, Math.ceil(ms / 1_000));
  return `${String(Math.floor(seconds / 60)).padStart(2, "0")}:${String(seconds % 60).padStart(2, "0")}`;
}

function targetValue(target: TargetOption) {
  return `${target.type}:${target.id}`;
}

export function SessionDesk({
  targets, timeZone, ready, session, recent, now, pending = false, error = "", notice = "", preview = false,
  onCommand, onRetry,
}: {
  targets: TargetOption[];
  timeZone: string;
  ready: boolean;
  session: Session | null;
  recent: Session[];
  now: number;
  pending?: boolean;
  error?: string;
  notice?: string;
  preview?: boolean;
  onCommand: (command: LockInCommand) => Promise<boolean>;
  onRetry?: () => void;
}) {
  const [targetKey, setTargetKey] = useState("");
  const [label, setLabel] = useState("");
  const [config, setConfig] = useState(DEFAULT_POMODORO);
  const [custom, setCustom] = useState(false);
  const startId = useRef<string | null>(null);
  const sessionRegion = useRef<HTMLDivElement>(null);
  const focusAfterChange = useRef(false);
  const active = session !== null;

  useEffect(() => {
    if (!focusAfterChange.current) return;
    focusAfterChange.current = false;
    sessionRegion.current?.focus();
  }, [active]);

  const phase = session ? roomPhase(session.config, session.clock, Math.max(
    session.clock.startedAtMs, session.clock.pausedAtMs ?? 0, now,
  )) : null;
  const runningConfig = session?.config ?? config;
  const phaseDuration = phase?.phase === "short_break" ? runningConfig.shortBreakMs :
    phase?.phase === "long_break" ? runningConfig.longBreakMs : runningConfig.focusMs;
  const remaining = phase?.remainingMs ?? (runningConfig.mode === "flow" ? phaseDuration : runningConfig.focusMs);
  const timeText = display(runningConfig.mode === "flow" ? phaseDuration - remaining : remaining);
  const progress = Math.max(0, phaseDuration - remaining);
  const valid = validCustomConfig(config);
  const linked = session?.target ? targets.find((target) =>
    target.id === session.target?.id && target.type === session.target?.type,
  ) : undefined;
  const date = new Intl.DateTimeFormat("en", { month: "short", day: "numeric", timeZone });

  async function run(command: LockInCommand) {
    const changesView = command.command === "start" || command.command === "save" || command.command === "discard";
    if (changesView) focusAfterChange.current = true;
    const ok = await onCommand(command);
    if (!ok && changesView) focusAfterChange.current = false;
    if (ok && command.command === "start") startId.current = null;
  }

  const activeControls = session && phase ? (
    <div className="focus-controls">
      {phase.phase !== "complete" && (
        <Button size="lg" onClick={() => void run({
          command: phase.paused ? "resume" : "pause", id: session.id, revision: session.clock.revision,
        })} disabled={pending}>
          {phase.paused ? <Play size={15} aria-hidden="true" /> : <Pause size={15} aria-hidden="true" />}
          {phase.paused ? "Resume" : "Pause"}
        </Button>
      )}
      <Button variant="primary" size="lg" disabled={pending}
        onClick={() => void run({ command: "save", id: session.id, revision: session.clock.revision })}>
        End &amp; save
      </Button>
    </div>
  ) : null;

  return (
    <>
      <div id="session" ref={sessionRegion} tabIndex={-1} role="region" aria-label="Personal session" className="focus-session">
        <Surface heading="h2" title="Personal session" actions={
          <Status kind={!ready ? "warning" : phase && !phase.paused && phase.phase === "focus" ? "success" : "info"}>
            {!ready ? (error ? "Offline" : "Connecting") : phase ? (phase.paused ? "Paused" : phaseLabels[phase.phase]) : "Ready"}
          </Status>
        }>
          <div className="focus-clock">
            <div className="focus-clock-top">
              <span className="focus-meta">{runningConfig.mode === "flow" ? "Flow timer" : "Pomodoro"}</span>
              {runningConfig.mode !== "flow" && <span className="focus-meta">Round {phase?.round ?? 1} / {runningConfig.rounds}</span>}
            </div>
            <output className="focus-time" aria-live="off" aria-label="Session time">{ready ? timeText : "–:––"}</output>
            <progress value={ready ? progress : 0} max={Math.max(1, phaseDuration)} aria-label="Current phase progress" />
          </div>
          {error && <p className="focus-error" role="alert">{error}</p>}
          {notice && <p role="status">{notice}</p>}
          {!ready ? (
            error ? <div><Button onClick={onRetry}>Retry connection</Button></div> : <p role="status">Connecting to your session…</p>
          ) : session && phase ? (
            <div className="focus-active">
              <div className="focus-intention">
                <strong>{session.label || "Untitled focus"}</strong>
                {session.target && <small>{linked ? (preview ? linked.title : <Link href={linked.href}>{linked.title}</Link>) : "Linked objective"}</small>}
              </div>
              <div className="focus-controls">
                {activeControls}
                <Button variant="ghost" size="lg" disabled={pending} onClick={() => {
                  if (window.confirm("Discard this session without creating a focus log?")) {
                    void run({ command: "discard", id: session.id, revision: session.clock.revision });
                  }
                }}>Discard</Button>
              </div>
              <div className="focus-active-options">
                <ZenMode>
                  <p>{session.label || "Untitled focus"}</p>
                  <p>{phase.paused ? "Paused" : phaseLabels[phase.phase]} · Round {phase.round}/{session.config.rounds}</p>
                  <output className="focus-time" aria-live="off">{timeText}</output>
                  {activeControls}
                  {error && <p role="alert">{error}</p>}
                </ZenMode>
                {!preview && <PhaseAlerts marker={{ id: session.id, phase: phase.phase, round: phase.round }} />}
              </div>
            </div>
          ) : (
            <form className="focus-setup" onSubmit={(event) => {
              event.preventDefault();
              if (!valid) return;
              startId.current ??= crypto.randomUUID();
              const target = targets.find((item) => targetValue(item) === targetKey);
              void run({ command: "start", id: startId.current, label, config,
                ...(target ? { target: { type: target.type, id: target.id } } : {}) });
            }}>
              <div className="focus-fields">
                <TextField label="Intention" value={label} maxLength={200} disabled={pending}
                  placeholder="What will you work on?"
                  onChange={(event) => { startId.current = null; setLabel(event.currentTarget.value); }} />
                <Select label="Linked objective (optional)" value={targetKey} disabled={pending}
                  options={[{ value: "", label: "No linked record" }, ...targets.map((target) => ({
                    value: targetValue(target), label: `${target.type}: ${target.title}`,
                  }))]}
                  onChange={(event) => { startId.current = null; setTargetKey(event.currentTarget.value); }} />
              </div>
              <fieldset className="focus-profiles">
                <legend>Session preset</legend>
                {FOCUS_PROFILES.map((profile) => (
                  <Button key={profile.name} variant="ghost" disabled={pending} className="focus-preset"
                    aria-pressed={!custom && JSON.stringify(config) === JSON.stringify(profile.config)}
                    onClick={() => { startId.current = null; setConfig(profile.config); setCustom(false); }}>
                    <strong>{profile.name}</strong>
                    <small>{profile.config.mode === "flow" ? "Count up" : profile.description}</small>
                  </Button>
                ))}
                <Button variant="ghost" disabled={pending} className="focus-preset"
                  aria-expanded={custom} aria-controls="focus-custom"
                  onClick={() => {
                    setCustom(!custom);
                    if (config.mode === "flow") { startId.current = null; setConfig(DEFAULT_POMODORO); }
                  }}>
                  <strong>Custom</strong><SlidersHorizontal size={14} aria-hidden="true" />
                </Button>
              </fieldset>
              <div id="focus-custom" className="focus-fields" hidden={!custom}>
                {custom && customFields.map((field) => (
                  <TextField key={field.key} label={field.label} type="number" min={1} max={field.max} required
                    value={config[field.key] / field.scale || ""} disabled={pending}
                    onChange={(event) => {
                      startId.current = null;
                      const value = Number(event.currentTarget.value) * field.scale;
                      setConfig((current) => ({ ...current, [field.key]: value }));
                    }} />
                ))}
              </div>
              <div className="focus-submit">
                <Button type="submit" variant="primary" size="lg" disabled={pending || !valid}>
                  <Play size={15} aria-hidden="true" /> {pending ? "Starting…" : "Start session"}
                </Button>
                <p>{!valid ? "Choose valid intervals totaling 12 hours or less." : config.mode === "flow" ?
                  "Counts up to 12 hours." : `${config.focusMs / MINUTE} min focus${config.rounds > 1 ?
                    ` · ${config.shortBreakMs / MINUTE} min short break` : ""} · ${config.rounds} ${config.rounds === 1 ? "round" : "rounds"}`}</p>
              </div>
            </form>
          )}
        </Surface>
      </div>
      <div id="history" tabIndex={-1}>
        <Surface heading="h2" title="Recent sessions" actions={<History size={18} aria-hidden="true" />}>
          {!ready ? <p>{error ? "Session history is unavailable." : "Loading history…"}</p> : recent.length ? (
            <ul className="focus-rows focus-history">
              {recent.map((item) => (
                <li key={item.id}>
                  <div>
                    <strong>{item.label || "Untitled focus"}</strong>
                    <small>{item.endedMs !== null && <time dateTime={new Date(item.endedMs).toISOString()}>{date.format(item.endedMs)}</time>}
                      {item.endedMs !== null && " · "}{item.config.mode === "flow" ? "Flow" : "Pomodoro"}</small>
                  </div>
                  <div className="focus-history-value">
                    <span className="focus-meta">{item.outcome === "saved" ? `${Math.floor((item.focusMs ?? 0) / MINUTE)} min` : "Discarded"}</span>
                    {!preview && item.outcome === "saved" &&
                      <Link href={`/lock-in/report/${item.id}`} className="focus-link" aria-label={`Report for ${item.label || "untitled focus"}`}>Report <ArrowUpRight size={14} aria-hidden="true" /></Link>}
                  </div>
                </li>
              ))}
            </ul>
          ) : <Empty title="No completed sessions yet" description="Your recent sessions will appear here." />}
          {!preview && <Link href="/focus" className="focus-link">Open focus history <ArrowUpRight size={15} aria-hidden="true" /></Link>}
        </Surface>
      </div>
    </>
  );
}
