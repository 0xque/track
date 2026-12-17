import assert from "node:assert/strict";
import { mkdir } from "node:fs/promises";
import { resolve } from "node:path";
import { DatabaseSync } from "node:sqlite";
import { createRequire } from "node:module";

const [revision, scenario] = process.argv.slice(2);
assert(["before", "after"].includes(revision));
assert(["populated", "empty", "interactions"].includes(scenario));
assert(revision === "after" || scenario !== "interactions");

const origin = new URL(process.env.OVERVIEW_REVIEW_ORIGIN ?? "http://127.0.0.1:3147");
assert.equal(origin.hostname, "127.0.0.1");
assert(process.env.TRACK_PASSWORD, "Set the disposable review password.");
const require = createRequire(import.meta.url);
const { chromium } = require(process.env.PLAYWRIGHT_MODULE ?? "playwright");
const output = resolve("data/overview-review/screenshots");
await mkdir(output, { recursive: true });

const browser = await chromium.launch();
try {
  for (const viewport of scenario === "interactions"
    ? [{ width: 390, height: 844 }, { width: 1440, height: 1000 }]
    : [{ width: 1440, height: 1000 }, { width: 390, height: 844 }]) {
    const context = await browser.newContext({ viewport, reducedMotion: "reduce" });
    try {
      const page = await context.newPage();
      const openOverview = () => page.goto(new URL("/", origin).href);
      await openOverview();
      assert.equal(new URL(page.url()).pathname, "/login");
      await page.getByLabel("Password").fill(process.env.TRACK_PASSWORD);
      await page.getByRole("button", { name: "Sign in" }).click();
      await page.waitForURL(new URL("/", origin).href);
      await page.locator("#main").waitFor();

      if (scenario !== "interactions") {
        for (const theme of ["dark", "light"]) {
          if (theme === "light") await page.getByRole("button", { name: "Switch to light theme" }).click();
          await page.screenshot({ path: resolve(output, `${revision}-${scenario}-${viewport.width}-${theme}.png`), fullPage: true });
          if (revision === "after") {
            assert.equal(await page.evaluate(() => document.documentElement.scrollWidth), viewport.width);
          }
        }
        if (revision === "after" && scenario === "populated") {
          const priorities = page.getByRole("region", { name: "Priorities" });
          assert.equal(await priorities.getByText("Review the mechanics worksheet").count(), 1);
          await priorities.getByText("Send project notes").waitFor();
          await page.getByRole("link", { name: "Project working session" }).waitFor();
          await page.getByText("20 questions · 75% accuracy").waitFor();
          await page.getByText("35 min", { exact: true }).waitFor();
          await page.getByText("Physics mock exam", { exact: false }).waitFor();
        } else if (revision === "after") {
          await page.getByText("No open priorities").waitFor();
          await page.getByText("Nothing on the agenda today").waitFor();
          await page.getByText("No exam set").waitFor();
        }
        continue;
      }

      const expectedTheme = async (theme) => {
        const styles = await page.evaluate(() => {
          const root = document.documentElement;
          const body = getComputedStyle(document.body);
          return {
            theme: root.dataset.galleryTheme,
            dark: root.classList.contains("dark"),
            scheme: body.colorScheme,
            background: body.backgroundColor,
          };
        });
        assert.deepEqual(styles, theme === "light"
          ? { theme: "light", dark: false, scheme: "light", background: "rgb(250, 250, 250)" }
          : { theme: "dark", dark: true, scheme: "dark", background: "rgb(10, 10, 10)" });
      };
      await expectedTheme("dark");
      await page.getByRole("button", { name: "Switch to light theme" }).click();
      await expectedTheme("light");
      const palette = page.getByRole("dialog", { name: "Search and navigate" });
      await page.keyboard.press("Control+k");
      await palette.waitFor();
      assert.equal(await palette.evaluate((el) => getComputedStyle(el).colorScheme), "light");
      await page.keyboard.press("Escape");
      await page.getByRole("link", { name: "Calendar", exact: true }).first().click();
      await page.waitForURL("**/calendar");
      await page.reload();
      await expectedTheme("light");
      await page.getByRole("button", { name: "Switch to dark theme" }).click();
      await openOverview();
      await expectedTheme("dark");

      const details = page.locator(".overview-details > summary");
      await details.focus();
      assert(await details.evaluate((node) => node.matches(":focus-visible")));
      assert(await page.evaluate(() => matchMedia("(prefers-reduced-motion: reduce)").matches));
      await page.keyboard.press("Enter");
      await page.getByRole("button", { name: "Customize" }).click();
      await page.getByRole("button", { name: "Balanced", exact: true }).click();
      const legacy = await page.evaluate(() => {
        const layout = JSON.parse(localStorage.getItem("track.home.layout"));
        layout.order.reverse();
        layout.hidden = ["focus", "exam", "due", "assistant", "agenda"];
        localStorage.setItem("track.home.layout", JSON.stringify(layout));
        return layout;
      });
      await page.reload();
      await details.click();
      await page.getByRole("button", { name: "Customize" }).click();
      const show = page.getByRole("button", { name: "Show Habits", exact: true });
      const earlier = page.getByRole("button", { name: "Move Habits earlier", exact: true });
      await earlier.focus();
      await page.keyboard.press("Enter");
      await show.focus();
      const initial = await show.getAttribute("aria-pressed");
      await page.keyboard.press("Space");
      assert.equal(await show.getAttribute("aria-pressed"), initial === "true" ? "false" : "true");
      assert(await show.evaluate((node) => node === document.activeElement));
      const saved = await page.evaluate(() => localStorage.getItem("track.home.layout"));
      const next = JSON.parse(saved);
      assert.deepEqual([...next.order].sort(), [...legacy.order].sort());
      assert.notDeepEqual(next.order, legacy.order);
      assert(legacy.hidden.every((id) => next.hidden.includes(id)));
      await page.reload();
      await details.click();
      await page.getByRole("button", { name: "Customize" }).click();
      assert.equal(await page.evaluate(() => localStorage.getItem("track.home.layout")), saved);
      assert.equal(await show.getAttribute("aria-pressed"), initial === "true" ? "false" : "true");

      const captureTitle = `Overview review capture ${Date.now()}`;
      await page.getByRole("textbox", { name: "Quick capture" }).fill(captureTitle);
      await page.getByRole("button", { name: "Add task" }).click();
      await page.getByRole("status").filter({ hasText: "Task added." }).waitFor();
      await page.reload();
      const fixture = new DatabaseSync(resolve("data/overview-review/fixture.sqlite"), { readOnly: true });
      try {
        assert.equal(fixture.prepare("SELECT title FROM tasks WHERE title = ?").get(captureTitle)?.title, captureTitle);
      } finally {
        fixture.close();
      }

      const studyChart = page.locator(".overview-widget").filter({ hasText: "Study minutes, 14 days" });
      await details.click();
      assert.equal(await studyChart.locator(".overview-widget-content").count(), 0);
      await studyChart.locator("summary").click();
      await studyChart.locator(".overview-widget-content").waitFor();

      await page.getByRole("link", { name: "Start focus", exact: true }).click();
      await page.waitForURL("**/lock-in#session");
      const timer = page.getByRole("region", { name: "Personal session" });
      await timer.getByRole("button", { name: "Start session", exact: true }).click();
      await timer.getByRole("button", { name: "Pause", exact: true }).click();
      await timer.getByRole("button", { name: "Resume", exact: true }).waitFor();
      await openOverview();
      await page.getByRole("link", { name: "Resume focus", exact: true }).click();
      await timer.getByRole("button", { name: "Resume", exact: true }).click();
      await timer.getByRole("button", { name: "Pause", exact: true }).waitFor();
      page.once("dialog", (dialog) => dialog.accept());
      await timer.getByRole("button", { name: "Discard", exact: true }).click();
      await timer.getByRole("button", { name: "Start session", exact: true }).waitFor();
      assert.equal(await page.evaluate(() => document.documentElement.scrollWidth), viewport.width);
    } finally {
      await context.close();
    }
  }
} finally {
  await browser.close();
}
