export type WorkspaceTheme = "dark" | "light";

export const WORKSPACE_THEME_COOKIE = "track.theme";

export function workspaceTheme(value: unknown): WorkspaceTheme {
  return value === "light" ? "light" : "dark";
}

export function workspaceThemeCookie(theme: WorkspaceTheme, secure: boolean): string {
  return `${WORKSPACE_THEME_COOKIE}=${theme}; Path=/; Max-Age=31536000; SameSite=Lax${secure ? "; Secure" : ""}`;
}
