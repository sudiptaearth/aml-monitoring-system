import { render } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { AuthContext } from "../context/AuthContext";
import { hasAnyRole } from "../config/roles";

// Renders UI with a fixed auth state so components can be tested in isolation.
export function renderWithAuth(ui, { roles = [], status = "authenticated", route = "/" } = {}) {
  const user = status === "authenticated" ? { userId: "USR-1", username: "tester", displayName: "Tester", roles } : null;
  const value = {
    user,
    status,
    isAuthenticated: status === "authenticated",
    sessionNotice: null,
    hasAnyRole: (r) => hasAnyRole(user, r),
    login: async () => ({ status: "authenticated" }),
    logout: async () => {},
  };
  return render(
    <AuthContext.Provider value={value}>
      <MemoryRouter initialEntries={[route]}>{ui}</MemoryRouter>
    </AuthContext.Provider>,
  );
}
