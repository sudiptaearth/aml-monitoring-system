import { NavLink, useParams } from "react-router-dom";
import { AppShell } from "./AppShell";

// The case screens share a case-scoped tab bar. Findings are recorded as notes, and
// escalation and review as status changes, both on the workspace tab.
function CaseTabs() {
  const { caseId } = useParams();
  if (!caseId) return null;
  const base = `/investigations/${encodeURIComponent(caseId)}`;
  const tabs = [
    { to: base, label: "Workspace", end: true },
    { to: `${base}/evidence`, label: "Evidence" },
  ];
  return (
    <nav className="context-tabs" aria-label={`Case ${caseId}`}>
      <span className="context-tabs__label">Case {caseId}</span>
      {tabs.map((t) => (
        <NavLink
          key={t.to}
          to={t.to}
          end={t.end}
          className={({ isActive }) => `context-tabs__tab${isActive ? " context-tabs__tab--active" : ""}`}
        >
          {t.label}
        </NavLink>
      ))}
    </nav>
  );
}

export function InvestigatorLayout() {
  return <AppShell area="investigator" contextBar={<CaseTabs />} />;
}
