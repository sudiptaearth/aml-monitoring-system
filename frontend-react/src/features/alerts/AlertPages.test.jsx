import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { Route, Routes } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithAuth } from "../../test/renderWithAuth";
import { alertService } from "../../services/alertService";
import { customerRiskService } from "../../services/customerRiskService";
import { ApiError } from "../../utils/errors";
import { AlertDetailsPage } from "./AlertDetailsPage";
import { AlertQueuePage } from "./AlertQueuePage";

vi.mock("../../services/alertService", () => ({
  alertService: {
    getAlerts: vi.fn(),
    getAlertById: vi.fn(),
    getAssignees: vi.fn(),
    assign: vi.fn(),
    recordDisposition: vi.fn(),
  },
}));
vi.mock("../../services/customerRiskService", () => ({ customerRiskService: { getRiskProfile: vi.fn() } }));

const alert = {
  alertId: "AL-10001",
  customerId: "CUS-10025",
  ruleCode: "TM-002",
  ruleName: "Possible Structuring",
  ruleVersion: 1,
  severity: "HIGH",
  status: "NEW",
  assignee: null,
  assigneeName: null,
  caseId: null,
  version: 2,
  matchCount: 2,
  firstActivityAt: "2026-12-01T10:00:00Z",
  lastActivityAt: "2026-12-02T10:00:00Z",
  createdAt: "2026-12-22T06:00:00Z",
};
const match = (id, explanation) => ({
  matchId: id,
  triggerTransactionId: `TXN-${id}`,
  explanation,
  parameters: { minimumCount: 4, windowHours: 48 },
});
const details = {
  alert,
  actions: [],
  canAssign: true,
  canClose: true,
  matches: [match("m2", "5 cash deposits within 48 hours."), match("m1", "4 cash deposits within 48 hours.")],
  transactions: [
    {
      transactionId: "TXN-1",
      sourceEventId: "ev-1",
      transactionTimestamp: "2026-12-01T10:00:00Z",
      amount: 49000,
      currency: "INR",
      transactionType: "CASH_DEPOSIT",
      channel: "BRANCH",
      direction: "INCOMING",
    },
  ],
};

function renderAlerts(route, roles = ["AML_ANALYST"]) {
  return renderWithAuth(
    <Routes>
      <Route path="/alerts" element={<AlertQueuePage />} />
      <Route path="/alerts/:alertId" element={<AlertDetailsPage />} />
    </Routes>,
    { roles, route },
  );
}

describe("alert screens", () => {
  beforeEach(() => {
    alertService.getAlerts.mockReset().mockResolvedValue({ data: { content: [alert], totalElements: 1 } });
    alertService.getAlertById.mockReset().mockResolvedValue({ data: details });
    alertService.assign.mockReset();
    alertService.recordDisposition.mockReset();
    alertService.getAssignees.mockReset().mockResolvedValue({
      data: [{ userId: "USR-101", displayName: "Arjun Analyst", role: "AML_ANALYST" }],
    });
    customerRiskService.getRiskProfile.mockReset().mockResolvedValue({ data: { riskBand: "HIGH", riskScore: 71 } });
  });

  it("opens an alert from the queue and explains why it was raised", async () => {
    renderAlerts("/alerts");
    const row = (await screen.findByText("AL-10001")).closest("tr");
    expect(within(row).getByText("High")).toBeInTheDocument();
    expect(alertService.getAlerts).toHaveBeenCalledWith(expect.objectContaining({ sort: "severity,desc" }));

    await userEvent.click(row);

    expect(await screen.findByText("5 cash deposits within 48 hours.")).toBeInTheDocument();
    expect(alertService.getAlertById).toHaveBeenCalledWith("AL-10001");
    expect(screen.getByText("Minimum count: 4")).toBeInTheDocument();
    expect(screen.getByText("ev-1")).toBeInTheDocument();
    expect(screen.getByText("Rule matches grouped here (2)")).toBeInTheDocument();
  });

  it("offers Open case with the alert filled in, only to roles that work cases", async () => {
    const { unmount } = renderAlerts("/alerts/AL-10001");
    expect(await screen.findByRole("link", { name: "Open case" })).toHaveAttribute(
      "href",
      "/cases?fromAlert=AL-10001&customerId=CUS-10025&priority=HIGH",
    );
    unmount();
    renderAlerts("/alerts/AL-10001", ["AUDITOR"]);
    await screen.findByText("Why this was flagged");
    expect(screen.queryByRole("link", { name: "Open case" })).not.toBeInTheDocument();
  });

  it("takes filters from the link that opened the queue", async () => {
    renderAlerts("/alerts?status=OPEN&severity=HIGH&page=9");
    await screen.findByText("AL-10001");
    expect(alertService.getAlerts).toHaveBeenCalledWith(expect.objectContaining({ status: "OPEN", severity: "HIGH", page: 0 }));
  });

  it("assigns the alert and shows the new owner", async () => {
    alertService.assign.mockResolvedValue({
      data: { ...details, alert: { ...alert, assignee: "USR-101", assigneeName: "Arjun Analyst", status: "IN_REVIEW" } },
    });
    renderAlerts("/alerts/AL-10001");
    await userEvent.click(await screen.findByRole("button", { name: "Assign" }));
    await userEvent.selectOptions(await screen.findByLabelText("Assign to"), "USR-101");
    await userEvent.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Assign" }));
    expect(alertService.assign).toHaveBeenCalledWith("AL-10001", { assigneeId: "USR-101", version: 2 });
    expect(await screen.findByText("Alert assigned.")).toBeInTheDocument();
    expect(screen.getByText("Arjun Analyst")).toBeInTheDocument();
  });

  it("closes the alert only with an outcome and a rationale", async () => {
    const rationale = "Salary payments confirmed by the branch.";
    alertService.recordDisposition.mockResolvedValue({
      data: {
        ...details,
        canAssign: false,
        canClose: false,
        alert: { ...alert, status: "CLOSED_FALSE_POSITIVE" },
        actions: [{ id: 1, action: "CLOSED_FALSE_POSITIVE", detail: rationale, actorName: "Tester", createdAt: "2026-12-22T07:00:00Z" }],
      },
    });
    renderAlerts("/alerts/AL-10001");
    await userEvent.click(await screen.findByRole("button", { name: "Close alert" }));
    const dialog = within(screen.getByRole("dialog"));
    await userEvent.click(dialog.getByRole("button", { name: "Close alert" }));
    expect(dialog.getByText("Choose an outcome.")).toBeInTheDocument();
    expect(alertService.recordDisposition).not.toHaveBeenCalled();

    await userEvent.selectOptions(dialog.getByLabelText("Outcome"), "FALSE_POSITIVE");
    await userEvent.type(dialog.getByLabelText(/Rationale/), rationale);
    await userEvent.click(dialog.getByRole("button", { name: "Close alert" }));
    expect(alertService.recordDisposition).toHaveBeenCalledWith("AL-10001", { outcome: "FALSE_POSITIVE", rationale, version: 2 });
    expect(await screen.findByText("Closed as a false positive")).toBeInTheDocument();
    expect(screen.getByText(rationale)).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Open case" })).not.toBeInTheDocument();
  });

  it("shows the linked case instead of Open case, as a link only for case roles", async () => {
    const linked = { ...details, canAssign: false, canClose: false, alert: { ...alert, status: "LINKED_TO_CASE", caseId: "CASE-2026-00001" } };
    alertService.getAlertById.mockResolvedValue({ data: linked });
    const { unmount } = renderAlerts("/alerts/AL-10001");
    expect(await screen.findByRole("link", { name: "CASE-2026-00001" })).toHaveAttribute("href", "/investigations/CASE-2026-00001");
    expect(screen.queryByRole("link", { name: "Open case" })).not.toBeInTheDocument();
    unmount();
    renderAlerts("/alerts/AL-10001", ["AUDITOR"]);
    expect(await screen.findByText("CASE-2026-00001")).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "CASE-2026-00001" })).not.toBeInTheDocument();
  });

  it("shows the customer's risk, or that there is no rating", async () => {
    const { unmount } = renderAlerts("/alerts/AL-10001");
    expect(await screen.findByLabelText("Risk High, score 71")).toBeInTheDocument();
    unmount();
    customerRiskService.getRiskProfile.mockRejectedValue(new ApiError({ status: 404, message: "x" }));
    renderAlerts("/alerts/AL-10001");
    expect(await screen.findByText("Not rated")).toBeInTheDocument();
  });

  it("shows an error with a retry when the alert cannot be loaded", async () => {
    alertService.getAlertById.mockRejectedValue(new Error("boom"));
    renderAlerts("/alerts/AL-10001");
    expect(await screen.findByRole("alert")).toBeInTheDocument();
  });
});
