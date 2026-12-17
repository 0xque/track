"use client";

import Link from "next/link";
import { useActionState, useState } from "react";
import { Button, Checkbox, Select, Surface, TextField } from "@/vendor/querencia/Primitives";
import { ActionNotice } from "@/components/motion/action-notice";
import { deleteEventAction, saveEventAction, type EventActionState } from "../actions";
import {
  EVENT_CATEGORIES,
  RECURRENCES,
  REMINDER_OPTIONS,
  type EventFormValues,
} from "@/lib/calendar/model";

/** Create or edit one event. A failed save keeps what was typed. */
export function EventForm({
  values,
  eventId,
  returnTo,
  cancelHref,
}: {
  values: EventFormValues;
  eventId: number | null;
  returnTo: string;
  cancelHref: string;
}) {
  const [state, formAction, pending] = useActionState<EventActionState, FormData>(saveEventAction, null);
  const current = state && !state.ok && state.values ? state.values : values;

  return (
    <Surface title={eventId === null ? "New event" : "Edit event"} heading="h2">
      {state && !state.ok ? (
        <ActionNotice tone="error" role="alert">
          {state.message}
        </ActionNotice>
      ) : null}
      <form action={formAction} className="tk-form cal-form">
        <EventFields key={state && !state.ok ? (state.nonce ?? 0) : 0} values={current} />
        <input type="hidden" name="id" value={eventId ?? ""} />
        <input type="hidden" name="returnTo" value={returnTo} />
        <div className="tk-form-actions cal-form-actions">
          <Button type="submit" variant="primary" disabled={pending}>
            {pending ? "Saving" : eventId === null ? "Add event" : "Save changes"}
          </Button>
          <Link href={cancelHref} className="q-button" data-variant="ghost" prefetch={false}>
            Cancel
          </Link>
        </div>
      </form>
      {eventId !== null ? <DeleteEventForm id={eventId} returnTo={returnTo} /> : null}
    </Surface>
  );
}

function EventFields({ values }: { values: EventFormValues }) {
  const [allDay, setAllDay] = useState(values.all_day);
  const [repeat, setRepeat] = useState(values.recurrence);

  return (
    <div className="cal-editor-fields">
      <div data-wide>
        <TextField label="Title" name="title" required maxLength={200} defaultValue={values.title} autoFocus />
      </div>
      <TextField label="Date" name="date" type="date" required defaultValue={values.date} />
      <TextField label="Ends on (optional)" name="end_date" type="date" defaultValue={values.end_date} />
      <div data-wide>
        <Checkbox label="All day" name="all_day" checked={allDay} onChange={(event) => setAllDay(event.target.checked)} />
      </div>
      <TextField label="Start time" name="start_time" type="time" defaultValue={values.start_time} disabled={allDay} />
      <TextField label="End time" name="end_time" type="time" defaultValue={values.end_time} disabled={allDay} />
      <Select label="Category" name="category" defaultValue={values.category}
        options={EVENT_CATEGORIES.map((category) => ({ value: category, label: category }))} />
      <Select label="Repeats" name="recurrence" defaultValue={values.recurrence}
        onChange={(event) => setRepeat(event.target.value as EventFormValues["recurrence"])}
        options={RECURRENCES.map((option) => ({ value: option, label: option === "None" ? "Does not repeat" : option }))} />
      {repeat !== "None" ? (
        <TextField label="Repeat until (optional)" name="recurrence_until" type="date" defaultValue={values.recurrence_until} />
      ) : null}
      <Select label="Reminder" name="reminder_minutes" defaultValue={values.reminder_minutes}
        options={[{ value: "", label: "No reminder" }, ...REMINDER_OPTIONS.map((option) => ({
          value: String(option.minutes), label: option.label,
        }))]} />
      <TextField label="Location" name="location" maxLength={200} defaultValue={values.location} />
      <label className="cal-notes" data-wide>
        Notes
        <textarea name="notes" rows={3} maxLength={2000} defaultValue={values.notes} />
      </label>
      {repeat !== "None" ? (
        <p className="cal-hint" data-wide>Changes apply to every occurrence of this repeating event.</p>
      ) : null}
    </div>
  );
}

function DeleteEventForm({ id, returnTo }: { id: number; returnTo: string }) {
  return (
    <form
      action={deleteEventAction}
      className="cal-delete"
      onSubmit={(event) => {
        if (!window.confirm("Delete this event? This cannot be undone.")) event.preventDefault();
      }}
    >
      <input type="hidden" name="id" value={id} />
      <input type="hidden" name="returnTo" value={returnTo} />
      <Button type="submit" variant="ghost" className="cal-delete-button">
        Delete event
      </Button>
    </form>
  );
}
