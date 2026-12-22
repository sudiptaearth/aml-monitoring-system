import { Outlet } from "react-router-dom";
import { RepositoryLink } from "../components/common/RepositoryLink";

// Unauthenticated screens: login, MFA, recovery.
export function AuthLayout() {
  return (
    <div className="auth-layout">
      <main className="auth-layout__panel">
        <p className="auth-layout__brand">Sentinel AML</p>
        <Outlet />
        <p className="auth-layout__footer">
          Authorized use only. Activity is monitored and recorded.
        </p>
      </main>
      <footer>
        <RepositoryLink />
      </footer>
    </div>
  );
}
