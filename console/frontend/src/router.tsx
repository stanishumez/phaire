import { createRouter, createRoute, createRootRoute, Outlet, redirect } from "@tanstack/react-router";
import { AppLayout } from "./components/Layout";
import { LoginPage } from "./routes/login";
import { DashboardPage } from "./routes/dashboard";
import { HitlQueue } from "./routes/HitlQueue";
import { AgentsPage } from "./routes/agents";
import { AgentDetailPage } from "./routes/agent-detail";
import { ToolsPage } from "./routes/tools";
import { ToolDetailPage } from "./routes/tool-detail";
import { TracesPage } from "./routes/traces";
import { AuditPage } from "./routes/audit";
import { PoliciesPage } from "./routes/policies";
import { KillSwitchPage } from "./routes/kill-switch";
import { DpoPage } from "./routes/dpo";
import { getAccessToken } from "./lib/auth";

const rootRoute = createRootRoute({
  component: () => <Outlet />,
});

const loginRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: "/login",
  component: LoginPage,
});

const authRoute = createRoute({
  getParentRoute: () => rootRoute,
  id: "auth",
  beforeLoad: () => {
    if (!getAccessToken()) {
      throw redirect({ to: "/login" });
    }
  },
  component: AppLayout,
});

const indexRoute = createRoute({
  getParentRoute: () => authRoute,
  path: "/",
  component: DashboardPage,
});

const hitlRoute = createRoute({
  getParentRoute: () => authRoute,
  path: "/hitl",
  component: HitlQueue,
});

const agentsRoute = createRoute({
  getParentRoute: () => authRoute,
  path: "/agents",
  component: AgentsPage,
});

const agentDetailRoute = createRoute({
  getParentRoute: () => authRoute,
  path: "/agents/$agentId",
  component: AgentDetailPage,
});

const toolsRoute = createRoute({
  getParentRoute: () => authRoute,
  path: "/tools",
  component: ToolsPage,
});

const toolDetailRoute = createRoute({
  getParentRoute: () => authRoute,
  path: "/tools/$toolId",
  component: ToolDetailPage,
});

const tracesRoute = createRoute({
  getParentRoute: () => authRoute,
  path: "/traces",
  component: TracesPage,
});

const auditRoute = createRoute({
  getParentRoute: () => authRoute,
  path: "/audit",
  component: AuditPage,
});

const policiesRoute = createRoute({
  getParentRoute: () => authRoute,
  path: "/policies",
  component: PoliciesPage,
});

const killSwitchRoute = createRoute({
  getParentRoute: () => authRoute,
  path: "/kill-switch",
  component: KillSwitchPage,
});

const dpoRoute = createRoute({
  getParentRoute: () => authRoute,
  path: "/dpo",
  component: DpoPage,
});

const routeTree = rootRoute.addChildren([
  loginRoute,
  authRoute.addChildren([indexRoute, hitlRoute, agentsRoute, agentDetailRoute, toolsRoute, toolDetailRoute, tracesRoute, auditRoute, policiesRoute, killSwitchRoute, dpoRoute]),
]);

export const router = createRouter({ routeTree });

declare module "@tanstack/react-router" {
  interface Register {
    router: typeof router;
  }
}
