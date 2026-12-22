import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ruleService } from "../../services/ruleService";
import { renderWithAuth } from "../../test/renderWithAuth";
import { RuleManagementPage } from "./RuleManagementPage";

vi.mock("../../services/ruleService", () => ({ ruleService: { list: vi.fn(), proposeChange: vi.fn(), decide: vi.fn() } }));

const active = {
  ruleCode: "TM-001",
  ruleName: "High-Value Transaction",
  ruleVersion: 1,
  description: "Flags large transactions.",
  status: "ACTIVE",
  severity: "MEDIUM",
  parameters: { thresholds: { INR: 1000000, USD: 12000 } },
  effectiveFrom: "2026-01-01",
  effectiveTo: null,
  createdBy: "SYSTEM_SEED",
  approvedBy: "SYSTEM_SEED",
};
const pending = {
  ...active,
  ruleVersion: 2,
  status: "PENDING_APPROVAL",
  parameters: { thresholds: { INR: 800000, USD: 12000 } },
  effectiveFrom: null,
  createdBy: "USR-103",
  createdByName: "Meera Manager",
  approvedBy: null,
  changeReason: "More cash business",
};

function show(rules, roles) {
  ruleService.list.mockResolvedValue({ data: { content: rules, totalElements: rules.length } });
  renderWithAuth(<RuleManagementPage />, { roles });
}

describe("RuleManagementPage", () => {
  beforeEach(() => vi.resetAllMocks());

  it("shows analysts a rule's thresholds without a way to change them", async () => {
    show([active], ["AML_ANALYST"]);
    await userEvent.click(await screen.findByText("High-Value Transaction"));
    expect(screen.getByText(/Thresholds: INR .*USD 12/)).toBeInTheDocument();
    expect(screen.getByText("Flags large transactions.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Change thresholds" })).not.toBeInTheDocument();
  });

  it("sends a threshold change for approval, leaving the other values alone", async () => {
    ruleService.proposeChange.mockResolvedValue({ data: pending });
    show([active], ["COMPLIANCE_MANAGER"]);
    await userEvent.click(await screen.findByText("High-Value Transaction"));
    await userEvent.click(screen.getByRole("button", { name: "Change thresholds" }));
    await userEvent.type(screen.getByLabelText("Reason for the change"), "More cash business");
    await userEvent.click(screen.getByRole("button", { name: "Send for approval" }));
    expect(screen.getByText("Change at least one threshold.")).toBeInTheDocument();

    await userEvent.clear(screen.getByLabelText("Thresholds INR"));
    await userEvent.type(screen.getByLabelText("Thresholds INR"), "800000");
    await userEvent.click(screen.getByRole("button", { name: "Send for approval" }));
    expect(ruleService.proposeChange).toHaveBeenCalledWith("TM-001", {
      parameters: { thresholds: { INR: 800000, USD: 12000 } },
      reason: "More cash business",
    });
    expect(await screen.findByText("The change to TM-001 is waiting for approval.")).toBeInTheDocument();
  });

  it("lets a second person approve a proposal, seeing old and new thresholds", async () => {
    ruleService.decide.mockResolvedValue({ data: {} });
    show([pending, active], ["COMPLIANCE_ADMIN"]);
    await userEvent.click(await screen.findByText("Pending approval"));
    const dialog = within(screen.getByRole("dialog"));
    expect(dialog.getByText("Current thresholds")).toBeInTheDocument();
    await userEvent.click(dialog.getByRole("button", { name: "Approve" }));
    expect(ruleService.decide).toHaveBeenCalledWith("TM-001", 2, true);
    expect(await screen.findByText("TM-001 version 2 is now in force.")).toBeInTheDocument();
  });

  it("does not let the person who proposed a change approve it", async () => {
    show([{ ...pending, createdBy: "USR-1" }, active], ["COMPLIANCE_ADMIN"]);
    await userEvent.click(await screen.findByText("Pending approval"));
    expect(screen.queryByRole("button", { name: "Approve" })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Withdraw" })).toBeInTheDocument();
  });
});
