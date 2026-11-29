# Querencia UI source

These files come from [0xque/design](https://github.com/0xque/design) at
`fc2e84258b9895bd300fdd1accd3ad6fdd9e4188`. The published gallery and
copy registry are at [querencia.art](https://querencia.art).

| Local file | Upstream file |
| --- | --- |
| `Primitives.tsx` | `src/library/Primitives.tsx` |
| `primitives.css` | `src/library/primitives.css` |
| `tokens.css` | `src/library/tokens.css` |

Track uses Next.js with React, so the primitives run directly. On 2026-11-30 Track added React 19 Button ref typing and an optional heading
level to Surface for page hierarchy. The application CSS
adapts Track's legacy variables to the upstream semantic tokens.

The borrowed code is AGPL-3.0. See [LICENSE](LICENSE) and
[UPSTREAM-NOTICE.md](UPSTREAM-NOTICE.md). The local font files use the
upstream Fontsource families and carry their own OFL notices in
`public/fonts/querencia`.
