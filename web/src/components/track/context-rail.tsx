import styles from "./context-rail.module.css";

export type ContextRailEntry = {
  /** Existing, unique fragment target on this page, without the leading #. */
  target: string;
  label: string;
  detail?: string;
  description?: string;
};

/** A compact server-rendered index. Native anchors work without hydration. */
export function ContextRail({
  label,
  summary,
  entries,
}: {
  label: string;
  summary?: string;
  entries: readonly ContextRailEntry[];
}) {
  if (!entries.length) return null;
  return (
    <nav className={styles.rail} aria-label={label}>
      <div className={styles.header}>
        <span className={styles.heading}>{label}</span>
        {summary ? <span className={styles.summary}>{summary}</span> : null}
      </div>
      <ol className={styles.entries}>
        {entries.map(({ target, label: name, detail, description }) => (
          <li key={target}>
            <a href={`#${target}`} aria-label={description} className={styles.entry}>
              <span className={styles.marker} aria-hidden="true" />
              <span className={styles.label}>{name}</span>
              {detail ? <span className={styles.detail}>{detail}</span> : null}
            </a>
          </li>
        ))}
      </ol>
    </nav>
  );
}
