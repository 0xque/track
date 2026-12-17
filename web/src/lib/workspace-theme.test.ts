import assert from "node:assert/strict";
import { describe, it } from "node:test";
import { WORKSPACE_THEME_COOKIE, workspaceTheme, workspaceThemeCookie } from "./workspace-theme";

describe("workspace theme preference", () => {
  it("only accepts an explicitly opted-in light preference", () => {
    assert.equal(workspaceTheme("light"), "light");
    for (const value of [undefined, null, "", "dark", "Light", "unknown"]) {
      assert.equal(workspaceTheme(value), "dark");
    }
  });

  it("persists a non-auth preference on every route and marks HTTPS cookies Secure", () => {
    assert.equal(workspaceThemeCookie("light", true),
      `${WORKSPACE_THEME_COOKIE}=light; Path=/; Max-Age=31536000; SameSite=Lax; Secure`);
    assert.equal(workspaceThemeCookie("dark", false),
      `${WORKSPACE_THEME_COOKIE}=dark; Path=/; Max-Age=31536000; SameSite=Lax`);
  });
});
