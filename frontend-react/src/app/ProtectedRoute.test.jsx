import { screen } from "@testing-library/react";
import { Route, Routes } from "react-router-dom";
import { describe, expect, it } from "vitest";
import { ProtectedRoute } from "./ProtectedRoute";
import { renderWithAuth } from "../test/renderWithAuth";
import { ROLES } from "../config/roles";

function setup(options) {
  return renderWithAuth(
    <Routes>
      <Route path="/login" element={<p>Login screen</p>} />
      <Route
        path="/admin"
        element={
          <ProtectedRoute roles={[ROLES.COMPLIANCE_ADMIN]}>
            <p>Admin screen</p>
          </ProtectedRoute>
        }
      />
    </Routes>,
    { route: "/admin", ...options },
  );
}

describe("ProtectedRoute", () => {
  it("sends anonymous users to login", () => {
    setup({ status: "anonymous" });
    expect(screen.getByText("Login screen")).toBeInTheDocument();
  });

  it("shows access denied for the wrong role", () => {
    setup({ roles: [ROLES.AML_ANALYST] });
    expect(screen.getByRole("heading", { name: "Access denied" })).toBeInTheDocument();
  });

  it("renders the page for a permitted role", () => {
    setup({ roles: [ROLES.COMPLIANCE_ADMIN] });
    expect(screen.getByText("Admin screen")).toBeInTheDocument();
  });
});
