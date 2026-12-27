import { screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { alertService } from "../../services/alertService";
import { caseService } from "../../services/caseService";
import { dashboardService } from "../../services/dashboardService";
import { renderWithAuth } from "../../test/renderWithAuth";
import { ApiError } from "../../utils/errors";
import { DashboardPage } from "./DashboardPage";

vi.mock("../../services/alertService", () => ({ alertService: { getAlerts: vi.fn() } }));
vi.mock("../../services/caseService", () => ({ caseService: { getCases: vi.fn() } }));
vi.mock("../../services/dashboardService", () => ({ dashboardService: { getSummary: vi.fn() } }));

const summary = {
  alerts: { open: 17, unassigned: 12, openBySeverity: { HIGH: 6, MEDIUM: 11 } },
  cases: { open: 3, unassigned: 1, pendingApproval: 2 },
  transactions: { total: 5000, monitored: 4990, matched: 40, waiting: 10 },
  unavailableSections: [],
};

describe("DashboardPage", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    dashboardService.getSummary.mockResolvedValue({ data: summary });
    alertService.getAlerts.mockResolvedValue({
      data: { content: [{ alertId: "AL-10001", ruleName: "Possible Structuring", customerId: "CUS-1", severity: "HIGH" }] },
    });
    caseService.getCases.mockResolvedValue({ data: { content: [{ caseId: "CASE-2026-00001", title: "Review", status: "PENDING_APPROVAL" }] } });
  });

  it("gives an analyst the counts and their work, with links to the lists", async () => {
    renderWithAuth(<DashboardPage />, { roles: ["AML_ANALYST"] });
    expect(await screen.findByRole("link", { name: /^Open alerts/ })).toHaveAttribute("href", "/alerts?status=OPEN");
    expect(screen.getByRole("link", { name: /^High/ })).toHaveAttribute("href", "/alerts?status=OPEN&severity=HIGH");
    expect(await screen.findByRole("link", { name: "AL-10001" })).toBeInTheDocument();
    expect(await screen.findByText("Your open cases")).toBeInTheDocument();
    expect(caseService.getCases).toHaveBeenCalledWith(expect.objectContaining({ owner: "me", open: true }));
  });

  it("gives a manager the cases waiting for approval", async () => {
    renderWithAuth(<DashboardPage />, { roles: ["COMPLIANCE_MANAGER"] });
    expect(await screen.findByRole("link", { name: "CASE-2026-00001" })).toBeInTheDocument();
    expect(caseService.getCases).toHaveBeenCalledWith(expect.objectContaining({ status: "PENDING_APPROVAL" }));
  });

  it("shows read-only roles plain numbers and never asks for lists they can't open", async () => {
    renderWithAuth(<DashboardPage />, { roles: ["READ_ONLY_MANAGEMENT"] });
    expect(await screen.findByText("17")).toBeInTheDocument();
    expect(screen.queryByRole("link")).not.toBeInTheDocument();
    expect(alertService.getAlerts).not.toHaveBeenCalled();
    expect(caseService.getCases).not.toHaveBeenCalled();
  });

  it("leaves case counts out for fraud analysts", async () => {
    renderWithAuth(<DashboardPage />, { roles: ["FRAUD_ANALYST"] });
    await screen.findByText("17");
    expect(dashboardService.getSummary).toHaveBeenCalled();
    expect(screen.queryByText("Open cases")).not.toBeInTheDocument();
  });

  it("keeps showing the other numbers when one service is down", async () => {
    dashboardService.getSummary.mockResolvedValue({
      data: { ...summary, cases: undefined, unavailableSections: ["cases"] },
    });
    renderWithAuth(<DashboardPage />, { roles: ["AUDITOR"] });
    expect(await screen.findByText("Some numbers could not be loaded")).toBeInTheDocument();
    expect(screen.getByText("Unavailable: cases.")).toBeInTheDocument();
    expect(await screen.findByText("17")).toBeInTheDocument();
  });

  it("reports when the dashboard service itself cannot be reached", async () => {
    dashboardService.getSummary.mockRejectedValue(new ApiError({ status: 503, message: "Down" }));
    renderWithAuth(<DashboardPage />, { roles: ["AUDITOR"] });
    expect(await screen.findByText("Some numbers could not be loaded")).toBeInTheDocument();
    expect(screen.getByText("Down")).toBeInTheDocument();
  });
});
