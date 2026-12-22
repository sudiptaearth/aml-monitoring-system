import { useId, useState } from "react";
import { Navigate, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../../hooks/useAuth";
import { MOCK_AUTH_ENABLED } from "../../context/AuthContext";
import { ROLES, ROLE_LABELS } from "../../config/roles";

// Screen 1 (§12): LoginForm, PasswordField, MfaVerification, SessionNotice.

const NOTICES = {
  expired: "Your session has ended. Please sign in again.",
  signed_out: "You have signed out.",
};

export function SessionNotice({ notice }) {
  if (!notice || !NOTICES[notice]) return null;
  return (
    <p className={`notice ${notice === "expired" ? "notice--warning" : ""}`} role="status">
      {NOTICES[notice]}
    </p>
  );
}

export function PasswordField({ value, onChange, invalid }) {
  const id = useId();
  const [visible, setVisible] = useState(false);
  return (
    <div className="field">
      <label className="field__label" htmlFor={id}>
        Password
      </label>
      <div className="input-group">
        <input
          id={id}
          className="input"
          type={visible ? "text" : "password"}
          autoComplete="current-password"
          value={value}
          onChange={(e) => onChange(e.target.value)}
          aria-invalid={invalid}
          required
        />
        <button
          type="button"
          className="btn btn--ghost btn--sm"
          aria-pressed={visible}
          onClick={() => setVisible((v) => !v)}
        >
          {visible ? "Hide" : "Show"}
        </button>
      </div>
    </div>
  );
}

export function LoginForm({ onSuccess }) {
  const { login } = useAuth();
  const userId = useId();
  const roleId = useId();
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [mockRole, setMockRole] = useState(ROLES.AML_ANALYST);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  async function handleSubmit(event) {
    event.preventDefault();
    if (!MOCK_AUTH_ENABLED && (!username.trim() || !password)) {
      setError("Enter your username and password.");
      return;
    }
    setBusy(true);
    setError(null);
    try {
      const result = await login({ username: username.trim(), password, mockRole });
      setPassword("");
      if (result.status === "authenticated") onSuccess?.();
    } catch (err) {
      // Do not reveal whether the username or the password was wrong.
      setError(err.status === 401 ? "The username or password is incorrect, or the account is locked." : err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <form className="stack" onSubmit={handleSubmit} noValidate aria-describedby={error ? `${userId}-error` : undefined}>
      {MOCK_AUTH_ENABLED ? (
        <>
          <p className="notice notice--warning" role="note">
            Development sign-in: no backend is called. Pick a role to explore the portal.
          </p>
          <label className="field" htmlFor={roleId}>
            <span className="field__label">Role</span>
            <select id={roleId} className="input" value={mockRole} onChange={(e) => setMockRole(e.target.value)}>
              {Object.values(ROLES).map((r) => (
                <option key={r} value={r}>
                  {ROLE_LABELS[r]}
                </option>
              ))}
            </select>
          </label>
        </>
      ) : (
        <>
          <label className="field" htmlFor={userId}>
            <span className="field__label">Username</span>
            <input
              id={userId}
              className="input"
              autoComplete="username"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              required
            />
          </label>
          <PasswordField value={password} onChange={setPassword} invalid={!!error} />
        </>
      )}
      {error && (
        <p id={`${userId}-error`} className="field__error" role="alert">
          {error}
        </p>
      )}
      <button type="submit" className="btn btn--primary btn--block" disabled={busy}>
        {busy ? "Signing in…" : "Sign in"}
      </button>
      <p className="muted small">
        Forgot your password or locked out? Contact your Compliance Administrator or service desk to reset access.
      </p>
    </form>
  );
}

export function MfaVerification({ onSuccess }) {
  const { verifyMfa, cancelMfa } = useAuth();
  const id = useId();
  const [code, setCode] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  async function handleSubmit(event) {
    event.preventDefault();
    if (!/^\d{6}$/.test(code)) {
      setError("Enter the 6-digit code from your authenticator app.");
      return;
    }
    setBusy(true);
    setError(null);
    try {
      await verifyMfa(code);
      onSuccess?.();
    } catch (err) {
      setCode("");
      setError(err.status === 401 ? "That code is not valid or has expired." : err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <form className="stack" onSubmit={handleSubmit} noValidate>
      <h2 className="h3">Verify it's you</h2>
      <label className="field" htmlFor={id}>
        <span className="field__label">Authentication code</span>
        <input
          id={id}
          className="input"
          inputMode="numeric"
          autoComplete="one-time-code"
          maxLength={6}
          value={code}
          onChange={(e) => setCode(e.target.value.replace(/\D/g, ""))}
          aria-invalid={!!error}
        />
      </label>
      {error && (
        <p className="field__error" role="alert">
          {error}
        </p>
      )}
      <button type="submit" className="btn btn--primary btn--block" disabled={busy}>
        {busy ? "Verifying…" : "Verify"}
      </button>
      <button type="button" className="btn btn--ghost btn--block" onClick={cancelMfa}>
        Use a different account
      </button>
    </form>
  );
}

export function LoginPage() {
  const { status, sessionNotice } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const from = location.state?.from && location.state.from !== "/login" ? location.state.from : "/";

  if (status === "authenticated") return <Navigate to={from} replace />;
  const goNext = () => navigate(from, { replace: true });

  return (
    <section aria-labelledby="login-title" className="stack">
      <h1 id="login-title" className="h2">
        Sign in to the compliance portal
      </h1>
      <SessionNotice notice={sessionNotice} />
      {status === "mfa_required" ? <MfaVerification onSuccess={goNext} /> : <LoginForm onSuccess={goNext} />}
    </section>
  );
}
