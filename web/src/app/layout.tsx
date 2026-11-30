import type { Metadata } from "next";
import { cookies } from "next/headers";
import "./globals.css";
import "@/styles/tokens.css";
import "@/styles/base.css";
import "@/styles/shell.css";
import "@/styles/components.css";
import "@/styles/tables.css";
import "@/styles/pages.css";
import "@/styles/motion.css";
import "@/styles/atlas.css";
import "@/styles/track.css";
import "@/styles/life-os.css";
import "@/vendor/querencia/tokens.css";
import "@/styles/querencia-workspace.css";
import { TrackShell } from "@/components/track-shell";
import { WORKSPACE_THEME_COOKIE, workspaceTheme } from "@/lib/workspace-theme";

export const metadata: Metadata = {
  title: "Track",
  description: "A personal life operating system.",
  robots: { index: false, follow: false },
  icons: { icon: "/icon.svg" },
};

function sourceLink() {
  const configured = process.env.TRACK_SOURCE_URL;
  if (configured) {
    try {
      const url = new URL(configured);
      if (url.protocol === "https:" && !url.username && !url.password) return url.href;
    } catch {}
  }
  return process.env.NODE_ENV === "development"
    ? "https://github.com/0xque/track"
    : "/track-source.tar.gz";
}

export default async function Layout({ children }: { children: React.ReactNode }) {
  const theme = workspaceTheme((await cookies()).get(WORKSPACE_THEME_COOKIE)?.value);
  return (
    <html
      lang="en"
      className={theme === "dark" ? "track-theme dark" : "track-theme"}
      data-gallery-theme={theme}
    >
      <body>
        <TrackShell initialTheme={theme}>{children}</TrackShell>
        <footer className="track-source-notice">
          <a href={sourceLink()}>Corresponding source (AGPL-3.0)</a>
        </footer>
      </body>
    </html>
  );
}
