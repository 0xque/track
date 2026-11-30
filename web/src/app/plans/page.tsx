import Link from "next/link";
import { Plus } from "lucide-react";
import "@/styles/plans.css";
import { Page } from "@/components/track/page";
import { todayStr } from "@/lib/dates";
import { PLANS_TAB_LABELS } from "@/lib/plans/constants";
import { resolvePlansView } from "@/lib/plans/view";
import { GoalsTab } from "./_components/goals-tab";
import { HabitsTab } from "./_components/habits-tab";
import { PlansTabs } from "./_components/tabs-nav";
import { RoutinesTab } from "./_components/routines-tab";
import { TasksTab } from "./_components/tasks-tab";
import { TodayTab } from "./_components/today-tab";
import { WeekTab } from "./_components/week-tab";

export const dynamic = "force-dynamic";

type Params = { tab?: string | string[]; new?: string | string[]; week?: string | string[] };

export default async function PlansPage({ searchParams }: { searchParams: Promise<Params> }) {
  const view = resolvePlansView(await searchParams, todayStr());

  return (
    <Page
      kicker="Workspace"
      title="Plans & Goals"
      lede="Set your priorities and see how the work adds up."
      actions={<Link href="/plans?tab=tasks&new=task" className="q-button" data-variant="primary"><Plus size={16} aria-hidden="true" /> New task</Link>}
    >
      <PlansTabs active={view.tab} />
      <section aria-label={PLANS_TAB_LABELS[view.tab]} className="pl-section">
        {view.tab === "today" ? <TodayTab /> : null}
        {view.tab === "tasks" ? <TasksTab openForm={view.openTaskForm} /> : null}
        {view.tab === "goals" ? <GoalsTab /> : null}
        {view.tab === "habits" ? <HabitsTab /> : null}
        {view.tab === "routines" ? <RoutinesTab /> : null}
        {view.tab === "week" ? <WeekTab weekStart={view.weekStart} /> : null}
      </section>
    </Page>
  );
}
