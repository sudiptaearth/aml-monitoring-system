import { AppShell } from "./AppShell";

// Administration screens. The banner reminds admins that changes here are
// governed and audited (§4.7, §16 maker-checker).
export function AdminLayout() {
  return (
    <AppShell
      area="admin"
      contextBar={
        <p className="admin-banner" role="note">
          Administration area. Every change here is recorded in the audit trail.
        </p>
      }
    />
  );
}
