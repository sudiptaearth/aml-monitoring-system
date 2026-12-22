import { Navigate, useLocation } from "react-router-dom";
import { useAuth } from "../hooks/useAuth";
import { LoadingState } from "../components/common/StateViews";
import { AccessDeniedPage } from "../features/errors/AccessDeniedPage";

/**
 * Navigation guard only. It keeps users out of screens they cannot use, but it
 * does not secure data: every backend service enforces authorization and state
 * transitions itself (case study §12).
 */
export function ProtectedRoute({ children, roles }) {
  const { status, hasAnyRole } = useAuth();
  const location = useLocation();

  if (status === "loading") return <LoadingState label="Restoring your session…" fullPage />;
  if (status !== "authenticated") {
    return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  }
  if (roles && !hasAnyRole(roles)) return <AccessDeniedPage />;
  return children;
}
