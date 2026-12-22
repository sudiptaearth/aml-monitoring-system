import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { UserAdminPage } from "./UserAdminPage";
import { renderWithAuth } from "../../test/renderWithAuth";
import { ROLES } from "../../config/roles";
import { userAdminService } from "../../services/userAdminService";

vi.mock("../../services/userAdminService", async (orig) => {
  const actual = await orig();
  return {
    ...actual,
    userAdminService: { listUsers: vi.fn(), listRoles: vi.fn(), updateRoles: vi.fn(), updateStatus: vi.fn() },
  };
});

const users = [
  { userId: "USR-1", username: "tester", displayName: "Tester", team: "Ops", roles: ["COMPLIANCE_ADMIN"], status: "ACTIVE" },
  { userId: "USR-101", username: "analyst", displayName: "Arjun Analyst", team: "AML", roles: ["AML_ANALYST"], status: "LOCKED" },
];
const roles = [
  { code: "AML_ANALYST", name: "AML Analyst" },
  { code: "FRAUD_ANALYST", name: "Fraud Analyst" },
];

describe("UserAdminPage", () => {
  beforeEach(() => {
    vi.mocked(userAdminService.listUsers).mockResolvedValue({ data: users });
    vi.mocked(userAdminService.listRoles).mockResolvedValue({ data: roles });
    vi.mocked(userAdminService.updateRoles).mockResolvedValue({ data: {} });
    vi.mocked(userAdminService.updateStatus).mockResolvedValue({ data: {} });
  });

  it("lists users and does not offer actions on your own account", async () => {
    renderWithAuth(<UserAdminPage />, { roles: [ROLES.COMPLIANCE_ADMIN] });
    const own = (await screen.findByText("tester")).closest("tr");
    expect(within(own).getByText("You")).toBeInTheDocument();
    const other = screen.getByText("analyst").closest("tr");
    expect(within(other).getByRole("button", { name: "Unlock" })).toBeInTheDocument();
  });

  it("requires a reason before changing roles, then saves", async () => {
    renderWithAuth(<UserAdminPage />, { roles: [ROLES.COMPLIANCE_ADMIN] });
    const row = (await screen.findByText("analyst")).closest("tr");
    await userEvent.click(within(row).getByRole("button", { name: "Edit roles" }));
    await userEvent.click(screen.getByLabelText("Fraud Analyst"));
    await userEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(screen.getByRole("alert")).toHaveTextContent("Choose a reason.");
    expect(userAdminService.updateRoles).not.toHaveBeenCalled();

    await userEvent.selectOptions(screen.getByLabelText(/Reason/), "MOVER");
    await userEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(userAdminService.updateRoles).toHaveBeenCalledWith("USR-101", ["AML_ANALYST", "FRAUD_ANALYST"], "MOVER");
    expect(await screen.findByText(/Roles updated for Arjun Analyst/)).toBeInTheDocument();
  });

  it("unlocks a locked user with the unlock reason preselected", async () => {
    renderWithAuth(<UserAdminPage />, { roles: [ROLES.COMPLIANCE_ADMIN] });
    const row = (await screen.findByText("analyst")).closest("tr");
    await userEvent.click(within(row).getByRole("button", { name: "Unlock" }));
    await userEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(userAdminService.updateStatus).toHaveBeenCalledWith("USR-101", "ACTIVE", "UNLOCK_REQUEST");
  });
});
