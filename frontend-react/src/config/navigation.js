import { ROLE_GROUPS } from "./roles";

// Sidebar entries in the order of the case study §11 wireframe. `roles` hides links
// a user cannot use. Settings is not built yet.
export const NAV_ITEMS = Object.freeze([
  { to: "/", label: "Overview", end: true, roles: ROLE_GROUPS.ANY },
  { to: "/transactions", label: "Transactions", roles: ROLE_GROUPS.ANALYSTS },
  { to: "/risk-profiles", label: "Risk Profiles", roles: ROLE_GROUPS.ANALYSTS },
  { to: "/alerts", label: "Alerts", roles: ROLE_GROUPS.ALERT_READERS },
  { to: "/cases", label: "Cases", roles: ROLE_GROUPS.INVESTIGATORS },
  { to: "/investigations", label: "Investigations", roles: ROLE_GROUPS.INVESTIGATORS },
  { to: "/rules", label: "Rule Management", roles: ROLE_GROUPS.RULE_GOVERNANCE },
  { to: "/reports", label: "Reports", roles: ROLE_GROUPS.REPORTERS },
  { to: "/notifications", label: "Notifications", roles: ROLE_GROUPS.INVESTIGATORS },
  { to: "/analytics", label: "Operational Analytics", roles: ROLE_GROUPS.METRICS },
  { to: "/audit", label: "Audit Trail", roles: ROLE_GROUPS.AUDIT },
  { to: "/admin/users", label: "Users & Roles", roles: ROLE_GROUPS.ADMIN },
]);
