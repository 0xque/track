"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useRef, useState } from "react";
import { ArrowLeft, CalendarDays, History, LogOut, Menu, Moon, Search, Sun, Timer, Users } from "lucide-react";
import { logoutAction } from "@/app/actions";
import { Wordmark } from "@/components/brand/wordmark";
import { PageMotion } from "@/components/motion/page-motion";
import { LockInMiniPlayer } from "@/components/track/lock-in-mini-player";
import { CommandPalette } from "@/components/track/command-palette";
import { NavGroupSection, useCollapsedGroups } from "@/components/track/nav-group";
import { COMMAND_CENTER, NAV_GROUPS, NAV_LINKS, isNavActive } from "@/lib/nav";
import { type WorkspaceTheme, workspaceThemeCookie } from "@/lib/workspace-theme";
import { Button } from "@/vendor/querencia/Primitives";

const primaryLinks = [
  { ...COMMAND_CENTER, label: "Overview" },
  ...["/lock-in", "/calendar", "/focus"].flatMap((href) => {
    const link = NAV_LINKS.find((item) => item.href === href);
    return link ? [{ ...link, label: href === "/focus" ? "Focus history" : link.label }] : [];
  }),
];
const secondaryGroups = NAV_GROUPS.map((group) => ({
  ...group,
  items: group.items.filter((item) => !primaryLinks.some((link) => link.href === item.href)),
}));
const previewLinks = [
  { href: "#session", label: "Timer", icon: Timer },
  { href: "#schedule", label: "Schedule", icon: CalendarDays },
  { href: "#history", label: "History", icon: History },
  { href: "#rooms", label: "Rooms", icon: Users },
];

export function TrackShell({ children, initialTheme }: { children: React.ReactNode; initialTheme: WorkspaceTheme }) {
  const pathname = usePathname();
  const { collapsed, toggle } = useCollapsedGroups();
  const [expandedAt, setExpandedAt] = useState<string | null>(null);
  const [theme, setTheme] = useState(initialTheme);
  const menuButton = useRef<HTMLButtonElement>(null);
  const expanded = expandedAt === pathname;
  const preview = pathname === "/lock-in/preview";
  const ThemeIcon = theme === "dark" ? Sun : Moon;

  function toggleTheme() {
    const next = theme === "dark" ? "light" : "dark";
    document.documentElement.dataset.galleryTheme = next;
    document.documentElement.classList.toggle("dark", next === "dark");
    try {
      document.cookie = workspaceThemeCookie(next, location.protocol === "https:");
    } catch {
      // A blocked cookie should not prevent the theme from changing in this tab.
    }
    setTheme(next);
  }

  if (pathname === "/login") return <>{children}</>;

  return (
    <div className="shell tk-shell track-shell" data-preview={preview || undefined}>
      <a className="skip-link" href="#main">Skip to content</a>
      <aside className="sidebar">
        <div className="track-brand-row">
          <Link href={preview ? "#main" : "/"} className="track-brand" aria-label={preview ? "Track preview" : "Track home"}>
            <Wordmark size="sm" />
          </Link>
          {!preview && (
            <Button className="track-menu" ref={menuButton} variant="ghost" aria-expanded={expanded}
              aria-controls="track-modules" onClick={() => setExpandedAt(expanded ? null : pathname)}>
              <Menu size={16} aria-hidden="true" /> Modules
            </Button>
          )}
        </div>
        <nav className="primary-nav track-nav" aria-label={preview ? "Preview" : "Application"}>
          <div className="track-primary-links">
            {preview ? previewLinks.map(({ href, label, icon: Icon }) => (
              <a key={href} href={href} className="track-navlink">
                <Icon size={16} strokeWidth={1.65} aria-hidden="true" />
                <span>{label}</span>
              </a>
            )) : primaryLinks.map(({ href, label, icon: Icon }) => (
              <Link key={href} href={href} className="track-navlink"
                aria-current={isNavActive(href, pathname) ? "page" : undefined}>
                <Icon size={16} strokeWidth={1.65} aria-hidden="true" />
                <span>{label}</span>
              </Link>
            ))}
          </div>
          {!preview && (
            <div id="track-modules" className="track-modules" data-expanded={expanded}
              onKeyDown={(event) => {
                if (event.key !== "Escape" || !expanded) return;
                setExpandedAt(null);
                menuButton.current?.focus();
              }}>
              {secondaryGroups.map((group) => (
                <NavGroupSection key={group.id} group={group} pathname={pathname}
                  collapsed={collapsed[group.id] === true}
                  onToggle={() => toggle(group.id, collapsed[group.id] === true)} />
              ))}
            </div>
          )}
        </nav>
      </aside>
      <div className="tk-content">
        <header className="app-topbar tk-topbar track-topbar">
          {preview ? (
            <Link className="track-toolbar-link" href="/lock-in" prefetch={false}>
              <ArrowLeft size={15} aria-hidden="true" /> Back to workspace
            </Link>
          ) : (
            <form action="/search" method="get" role="search" className="tk-search track-search">
              <Search aria-hidden="true" size={16} strokeWidth={1.5} />
              <input type="search" name="q" placeholder="Search Track" aria-label="Search everything"
                minLength={2} maxLength={80} />
              <kbd aria-hidden="true">Ctrl K</kbd>
            </form>
          )}
          <div className="track-top-actions">
            {!pathname.startsWith("/lock-in") && <LockInMiniPlayer />}
            <Button className="track-icon-button" variant="ghost"
              aria-label={theme === "dark" ? "Switch to light theme" : "Switch to dark theme"}
              title={theme === "dark" ? "Switch to light theme" : "Switch to dark theme"}
              onClick={toggleTheme}>
              <ThemeIcon size={17} aria-hidden="true" />
            </Button>
            {!preview && (
              <form action={logoutAction}>
                <Button type="submit" className="track-icon-button" variant="ghost" aria-label="Sign out" title="Sign out">
                  <LogOut size={17} strokeWidth={1.5} aria-hidden="true" />
                </Button>
              </form>
            )}
          </div>
        </header>
        <PageMotion>{children}</PageMotion>
      </div>
      {!preview && <CommandPalette />}
    </div>
  );
}
