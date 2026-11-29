import { Workspace, type ScheduleEntry } from "../workspace";
import { PreviewTimer } from "./preview-timer";

const entries: ScheduleEntry[] = [
  { id: "reading", time: "9:30 AM", title: "Read the design notes", detail: "Study · 30 min" },
  { id: "prototype", time: "11:00 AM", title: "Prototype review", detail: "Project · 45 min" },
  { id: "review", time: "3:00 PM", title: "Weekly review", detail: "Personal · 25 min" },
];

export default function LockInPreview() {
  return (
    <Workspace preview dateLabel="Monday, November 30, 2026" entries={entries}>
      <PreviewTimer />
    </Workspace>
  );
}
