import { screen, within } from "@testing-library/react";
import { Route, Routes } from "react-router-dom";
import { describe, expect, it } from "vitest";
import { AnalystLayout } from "./AnalystLayout";
import { AuthLayout } from "./AuthLayout";
import { renderWithAuth } from "../test/renderWithAuth";
import { ROLES } from "../config/roles";

function setup(Layout, options) {
  return renderWithAuth(
    <Routes>
      <Route element={<Layout />}>
        <Route path="/" element={<p>Page content</p>} />
      </Route>
    </Routes>,
    { route: "/", ...options },
  );
}

describe("layouts", () => {
  it.each([
    ["the sign-in page", AuthLayout, { status: "anonymous" }],
    ["the portal pages", AnalystLayout, { roles: [ROLES.AML_ANALYST] }],
  ])("link to the repository in the footer of %s", (_, Layout, options) => {
    setup(Layout, options);
    expect(screen.getByText("Page content")).toBeInTheDocument();
    const footer = screen.getByRole("contentinfo");
    const link = within(footer).getByRole("link", { name: /^github\.com\/sudiptaearth\/aml-monitoring-system/ });
    expect(link).toHaveAttribute("href", "https://github.com/sudiptaearth/aml-monitoring-system");
    expect(link).toHaveAttribute("target", "_blank");
    expect(link).toHaveAttribute("rel", expect.stringContaining("noopener"));
  });
});
