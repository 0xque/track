"use client";

import { Plus } from "lucide-react";
import { useActionState } from "react";
import { createRowAction, type ActionState } from "@/app/actions";
import { Button, TextField } from "@/vendor/querencia/Primitives";

export function QuickCapture() {
  const [state, action, pending] = useActionState<ActionState, FormData>(
    createRowAction.bind(null, "tasks"),
    null,
  );
  return (
    <form action={action} className="overview-capture">
      <TextField
        label="Quick capture"
        name="title"
        placeholder="Add a task"
        required
        maxLength={2000}
        aria-invalid={state?.ok === false}
      />
      <Button type="submit" disabled={pending}>
        <Plus size={16} aria-hidden="true" />
        {pending ? "Adding…" : "Add task"}
      </Button>
      {state && <p role={state.ok ? "status" : "alert"}>{state.message}</p>}
    </form>
  );
}
