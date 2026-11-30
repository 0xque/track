import { mkdirSync } from "node:fs";
import { resolve } from "node:path";
import { openDatabase } from "../../src/lib/db";
import { addDays, todayStr } from "../../src/lib/dates";

const mode = process.argv[2];
if (mode !== "empty" && mode !== "populated") {
  throw new Error("Use fixture.ts empty or fixture.ts populated.");
}
if (process.env.TRACK_TZ !== "UTC" || process.env.TRACK_TIMEZONE !== "UTC") {
  throw new Error("Run the fixture and review server with TRACK_TZ=UTC and TRACK_TIMEZONE=UTC.");
}

const db = openDatabase(":memory:");
try {
  db.exec("DELETE FROM exams; DELETE FROM chapters;");
  if (mode === "populated") {
    const today = todayStr();
    const yesterday = addDays(today, -1);
    const task = db.prepare("INSERT INTO tasks (title, priority, due, status) VALUES (?, ?, ?, ?)");
    task.run("Review the mechanics worksheet", "High", yesterday, "Doing");
    task.run("Outline the research notes", "High", today, "To do");
    task.run("Plan next week’s practice", "Medium", null, "To do");
    task.run("Send project notes", "Low", today, "To do");
    db.prepare("INSERT INTO exams (name, date, target_pct) VALUES (?, ?, ?)")
      .run("Physics mock exam", addDays(today, 6), 85);
    db.prepare("INSERT INTO events (title, date, all_day) VALUES (?, ?, 1)")
      .run("Reading group", today);
    db.prepare("INSERT INTO events (title, date, start_time, end_time) VALUES (?, ?, ?, ?)")
      .run("Project working session", today, "16:00", "16:45");
    db.prepare("INSERT INTO study_sessions (date, subject, minutes, questions, correct, created_at) VALUES (?, ?, ?, ?, ?, ?)")
      .run(today, "Physics", 40, 20, 15, `${today} 08:20:00`);
    db.prepare("INSERT INTO focus_sessions (date, label, minutes, created_at) VALUES (?, ?, ?, ?)")
      .run(today, "Reading", 35, `${today} 09:30:00`);
  }

  const directory = resolve("data/overview-review");
  mkdirSync(directory, { recursive: true, mode: 0o700 });
  const file = resolve(directory, "fixture.sqlite");
  db.prepare("VACUUM INTO ?").run(file);
  console.log(file);
} finally {
  db.close();
}
