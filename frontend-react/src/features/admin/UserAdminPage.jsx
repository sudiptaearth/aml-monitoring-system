import { useId, useState } from "react";
import { PageHeader } from "../../components/common/PageHeader";
import { DataTable } from "../../components/common/DataTable";
import { Modal } from "../../components/common/Modal";
import { SuccessNotice } from "../../components/common/StateViews";
import { useApiQuery } from "../../hooks/useApiQuery";
import { useAuth } from "../../hooks/useAuth";
import { ROLE_LABELS } from "../../config/roles";
import { SCREENS } from "../../config/screens";
import { ADMIN_REASONS, userAdminService } from "../../services/userAdminService";
import { toApiError } from "../../utils/errors";
import { formatDateTime } from "../../utils/format";

const STATUS_TONE = { ACTIVE: "success", LOCKED: "warning", DISABLED: "neutral" };

function StatusPill({ status }) {
  return <span className={`badge badge--${STATUS_TONE[status] ?? "neutral"}`}>{status}</span>;
}

function ReasonSelect({ value, onChange }) {
  const id = useId();
  return (
    <label className="field" htmlFor={id}>
      <span className="field__label">Reason (recorded in the audit trail)</span>
      <select id={id} className="input" value={value} onChange={(e) => onChange(e.target.value)} required>
        <option value="">Choose a reason…</option>
        {ADMIN_REASONS.map((r) => (
          <option key={r.value} value={r.value}>
            {r.label}
          </option>
        ))}
      </select>
    </label>
  );
}

/**
 * Screen 18 (§12): accounts, roles and status under strict controls. Every
 * change needs a reason code, is audited by identity-service, and signs the
 * user out so new access applies at their next sign-in. You cannot edit
 * your own access.
 */
export function UserAdminPage() {
  const { user: me } = useAuth();
  const users = useApiQuery(() => userAdminService.listUsers(), []);
  const roles = useApiQuery(() => userAdminService.listRoles(), []);
  const [editing, setEditing] = useState(null); // { user, mode: "roles" | "status" }
  const [selectedRoles, setSelectedRoles] = useState([]);
  const [nextStatus, setNextStatus] = useState("ACTIVE");
  const [reason, setReason] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState(null);

  function open(user, mode) {
    setEditing({ user, mode });
    setSelectedRoles(user.roles);
    setNextStatus(user.status === "ACTIVE" ? "LOCKED" : "ACTIVE");
    setReason(mode === "status" && user.status === "LOCKED" ? "UNLOCK_REQUEST" : "");
    setError(null);
  }

  function close() {
    if (!busy) setEditing(null);
  }

  async function save() {
    if (!reason) {
      setError("Choose a reason.");
      return;
    }
    if (editing.mode === "roles" && selectedRoles.length === 0) {
      setError("A user needs at least one role. To remove access, disable the account instead.");
      return;
    }
    setBusy(true);
    setError(null);
    try {
      const { user, mode } = editing;
      if (mode === "roles") await userAdminService.updateRoles(user.userId, selectedRoles, reason);
      else await userAdminService.updateStatus(user.userId, nextStatus, reason);
      setNotice(
        mode === "roles"
          ? `Roles updated for ${user.displayName}. They will see the change at their next sign-in.`
          : `${user.displayName} is now ${nextStatus.toLowerCase()}.`,
      );
      setEditing(null);
      users.reload();
    } catch (err) {
      const apiError = toApiError(err);
      setError(apiError.status === 422 ? "You cannot change your own access." : apiError.message);
    } finally {
      setBusy(false);
    }
  }

  const columns = [
    { key: "username", header: "Username" },
    { key: "displayName", header: "Name" },
    { key: "team", header: "Team" },
    { key: "roles", header: "Roles", render: (u) => u.roles.map((r) => ROLE_LABELS[r] ?? r).join(", ") },
    { key: "status", header: "Status", render: (u) => <StatusPill status={u.status} /> },
    { key: "lastLoginAt", header: "Last sign-in", render: (u) => (u.lastLoginAt ? formatDateTime(u.lastLoginAt) : "—") },
    {
      key: "actions",
      header: "Actions",
      render: (u) =>
        u.userId === me?.userId ? (
          <span className="muted">You</span>
        ) : (
          <span className="row-actions">
            <button type="button" className="btn btn--secondary btn--sm" onClick={() => open(u, "roles")}>
              Edit roles
            </button>{" "}
            <button type="button" className="btn btn--secondary btn--sm" onClick={() => open(u, "status")}>
              {u.status === "ACTIVE" ? "Lock" : "Unlock"}
            </button>
          </span>
        ),
    },
  ];

  const rows = users.data ?? [];
  const roleOptions = roles.data ?? [];

  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader
        title={SCREENS.users.title}
        subtitle={SCREENS.users.purpose}
        breadcrumbs={[{ label: "Administration" }, { label: "Users & Roles" }]}
      />
      {notice && <SuccessNotice>{notice}</SuccessNotice>}
      <DataTable
        caption="Users"
        columns={columns}
        rows={rows}
        rowKey={(u) => u.userId}
        loading={users.loading}
        error={users.error}
        onRetry={users.reload}
        page={0}
        size={Math.max(rows.length, 10)}
        totalElements={rows.length}
        pageSizeOptions={[Math.max(rows.length, 10)]}
        emptyMessage="No users found."
      />

      <Modal
        open={!!editing}
        busy={busy}
        title={
          editing?.mode === "roles"
            ? `Edit roles: ${editing.user.displayName}`
            : `${editing?.user.status === "ACTIVE" ? "Lock" : "Unlock"} account: ${editing?.user.displayName ?? ""}`
        }
        onClose={close}
        footer={
          <>
            <button type="button" className="btn btn--secondary" onClick={close} disabled={busy}>
              Cancel
            </button>
            <button type="button" className="btn btn--primary" onClick={save} disabled={busy}>
              {busy ? "Saving…" : "Save"}
            </button>
          </>
        }
      >
        {editing && (
          <div className="stack">
            {editing.mode === "roles" ? (
              <fieldset className="field">
                <legend className="field__label">Roles</legend>
                {roleOptions.map((r) => (
                  <label key={r.code} className="checkbox">
                    <input
                      type="checkbox"
                      checked={selectedRoles.includes(r.code)}
                      onChange={(e) =>
                        setSelectedRoles((cur) => (e.target.checked ? [...cur, r.code] : cur.filter((c) => c !== r.code)))
                      }
                    />{" "}
                    {r.name}
                  </label>
                ))}
              </fieldset>
            ) : (
              <p>
                {nextStatus === "ACTIVE"
                  ? "The user will be able to sign in again and their failed-attempt count is reset."
                  : "The user is signed out now and cannot sign in until unlocked."}
              </p>
            )}
            <ReasonSelect value={reason} onChange={setReason} />
            <p className="muted">The user is signed out so the change applies at their next sign-in.</p>
            {error && (
              <p className="field__error" role="alert">
                {error}
              </p>
            )}
          </div>
        )}
      </Modal>
    </section>
  );
}
