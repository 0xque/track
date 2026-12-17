import assert from "node:assert/strict";
import { after, afterEach, before, beforeEach, describe, it } from "node:test";
import { focusTotals, studyTotals, tasksDueByToday, topPriorities } from "../../lib/queries";
import { addDays, todayStr } from "../../lib/dates";
import { getDb } from "../../lib/db";
import { closeTestDb, installTestDb } from "../../lib/testing/test-db";
import { agendaRows } from "./agenda-rows";
import { priorityRows, todayAgenda } from "./data";

describe("Overview with a disposable Track database", () => {
  const today = todayStr();
  const now = new Date(`${today}T12:00:00Z`);
  const tomorrow = addDays(today, 1);
  const yesterday = addDays(today, -1);

  before(() => {
    const db = installTestDb();
    db.exec("DELETE FROM exams");
  });
  beforeEach(() => getDb().exec("BEGIN"));
  afterEach(() => getDb().exec("ROLLBACK"));
  after(closeTestDb);

  it("returns honest empty activity and task lists before anything is logged", () => {
    assert.deepEqual(priorityRows(topPriorities(), tasksDueByToday()), []);
    assert.deepEqual(todayAgenda(today, now).entries, []);
    assert.deepEqual(studyTotals(7, today), { minutes: 0, questions: 0, correct: 0, accuracy: null });
    assert.deepEqual(focusTotals(7, today), { minutes: 0, sessions: 0, distractions: 0 });
  });

  it("keeps ranked tasks first and adds due tasks exactly once", () => {
    const insert = getDb().prepare("INSERT INTO tasks (title, priority, due, status) VALUES (?, ?, ?, ?)");
    insert.run("Shared overdue", "High", yesterday, "Doing");
    insert.run("Due later", "High", tomorrow, "To do");
    insert.run("Undated priority", "High", null, "To do");
    insert.run("Due today", "Low", today, "To do");
    insert.run("Already finished", "High", today, "Done");

    const rows = priorityRows(topPriorities(), tasksDueByToday());
    assert.deepEqual(rows.map((row) => row.title), [
      "Shared overdue", "Due later", "Undated priority", "Due today",
    ]);
    assert.equal(rows[0]?.status, "Doing");
    assert.equal(rows[0]?.due, yesterday);
  });

  it("does not count future logs in a seven-day readout", () => {
    const db = getDb();
    const study = db.prepare("INSERT INTO study_sessions (date, subject, minutes, questions, correct, created_at) VALUES (?, 'Physics', ?, ?, ?, ?)");
    const focus = db.prepare("INSERT INTO focus_sessions (date, label, minutes, created_at) VALUES (?, 'Writing', ?, ?)");
    study.run(today, 40, 20, 15, `${today} 09:00:00`);
    study.run(addDays(today, -6), 20, 10, 9, `${addDays(today, -6)} 09:00:00`);
    study.run(tomorrow, 101, 20, 20, `${tomorrow} 09:00:00`);
    focus.run(today, 30, `${today} 10:00:00`);
    focus.run(tomorrow, 97, `${tomorrow} 09:00:00`);

    assert.deepEqual(studyTotals(7, today), { minutes: 60, questions: 30, correct: 24, accuracy: 80 });
    assert.deepEqual(focusTotals(7, today), { minutes: 30, sessions: 1, distractions: 0 });
  });

  it("includes real calendar events and same-day logs with a now marker between timed entries", () => {
    const db = getDb();
    db.prepare("INSERT INTO study_sessions (date, subject, minutes, created_at) VALUES (?, 'Physics', 40, ?)")
      .run(today, `${today} 09:00:00`);
    db.prepare("INSERT INTO focus_sessions (date, label, minutes, created_at) VALUES (?, 'Writing', 30, ?)")
      .run(today, `${today} 10:00:00`);
    const insert = db.prepare("INSERT INTO events (title, date, start_time, all_day, recurrence) VALUES (?, ?, ?, ?, ?)");
    insert.run("Daily conference", yesterday, "23:59", 0, "Daily");
    insert.run("All-day event", today, null, 1, "None");
    const { entries } = todayAgenda(today, now);
    assert.deepEqual(entries.filter((entry) => entry.kind === "event").map((entry) => entry.title), [
      "All-day event", "Daily conference",
    ]);
    assert.deepEqual(entries.filter((entry) => entry.kind === "log").map((entry) => entry.detail).sort(), ["Focus", "Study"]);

    const rows = agendaRows(entries, "22:30");
    assert.equal(rows.sorted[0]?.title, "All-day event");
    assert.equal(rows.sorted[rows.nowBefore]?.title, "Daily conference");
    assert.equal(agendaRows(entries, "23:59").nowBefore, -1);
    assert.equal(agendaRows(entries.filter((entry) => entry.kind === "event"), "22:30").nowBefore, -1);
  });
});
