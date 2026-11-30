# Overview design

The existing Track shell owns navigation, theme and scrolling. Overview uses the shell’s Querencia canvas, type, text and border tokens. At desktop widths the content uses twelve equal columns, with seven for priorities and five for the agenda. At phone widths the sections follow document order in a single column. The date and focus action sit next to Today on wide screens and stack on narrow ones.

The Today heading, plain list rows and ruled metrics establish hierarchy. Text and semantically labelled status indicators carry state. Button, TextField, Status, Empty, Stat and Segmented come from Track’s existing Querencia vendor copy. The focus link uses the same primary treatment and remains a link. The agenda uses the selection primitive and a semantic list so event titles and times stay visible at rest.

Native disclosures reveal saved widgets. Each widget mounts its contents when opened. Customize keeps each widget’s controls in the document while its visibility changes, which keeps keyboard focus on the control. The design introduces no new animation. Querencia’s selection indicator already checks the reduced-motion preference.

## Querencia source

The local gallery checkout identified commit `fc2e84258b9895bd300fdd1accd3ad6fdd9e4188`. Its `public/library/registry.json` identifies the registry as 0.14.1. Overview uses Track’s checked-in copies of `src/library/Primitives.tsx`, `src/library/primitives.css` and `src/library/tokens.css`. The existing vendor README records Track’s adjustments to Button refs and Surface heading levels. The vendor LICENSE and UPSTREAM-NOTICE match the bytes in the pinned gallery’s public registry. The Track licenses and corresponding-source build step still apply. [Pinned registry](https://github.com/0xque/design/blob/fc2e84258b9895bd300fdd1accd3ad6fdd9e4188/public/library/registry.json)

The registry’s `MorphTimeline.tsx` reads labels for the active scrubber position. The gallery’s `OverviewTimeline.tsx` contains demonstration intervals and reveals its plot through a morph. Neither gives this page a compact list of always-readable titles. The existing Segmented control provides All, Events and Logs views using ordinary labelled buttons. The date is fixed to Today. Adding a date-range picker would introduce navigation already available through Calendar.
