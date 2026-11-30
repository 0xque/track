# Today’s priorities: Android review

The first panel under the greeting is now the actionable task list. It presents
the real backlog totals and today’s five locally ranked priorities, without
changing how the engine chooses their order. Exams, habits and Study still
render below it; data dependencies and focus/session behavior are unchanged.

- `MobileSectionHeading` gives the section a visible hierarchy and a TalkBack
  heading landmark.
- `MobileCommand` gives an action its own 48 dp target and an accessible name.
  Reading a task title does not mark it done. Completing it calls the existing
  local write and lets the next real snapshot remove the row.
- The add form offers an explicit button as well as the keyboard’s Done action.
  It keeps the current draft across a normal recreation, submits through the
  existing callback, and rejects blank input.

## Phone review (disposable test instance)

1. Populate zero tasks, then more than five including due-today and overdue
   tasks. Check the counts, order, overflow text, long labels and large text.
2. Add a task offline by button and another by keyboard. Try blank input. Rotate
   with a draft entered; the unsent text should remain.
3. Tap a task title and then its separate Done command. Only the latter should
   mark it complete. Verify the write and pending state offline, and that a
   reconnect does not create an extra task.
4. Navigate with TalkBack through the heading, task names and item-specific
   completion actions. Check app drawer, Settings, navigation and the study and
   habit controls still work normally.
