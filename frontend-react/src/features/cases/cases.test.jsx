import { fireEvent, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { Route, Routes, useLocation } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ROLES } from "../../config/roles";
import { caseService } from "../../services/caseService";
import { alertService } from "../../services/alertService";
import { customerRiskService } from "../../services/customerRiskService";
import { renderWithAuth } from "../../test/renderWithAuth";
import { ApiError } from "../../utils/errors";
import { EvidencePage } from "../investigations/EvidencePage";
import { InvestigationListPage } from "../investigations/InvestigationListPage";
import { InvestigationWorkspacePage } from "../investigations/InvestigationWorkspacePage";
import { CaseQueuePage } from "./CaseQueuePage";

vi.mock("../../services/caseService", () => ({
  caseService: {
    getCases: vi.fn(),
    getCase: vi.fn(),
    getAssignees: vi.fn(),
    createCase: vi.fn(),
    assign: vi.fn(),
    changeStatus: vi.fn(),
    addNote: vi.fn(),
    addEvidence: vi.fn(),
    recordDecision: vi.fn(),
    createTask: vi.fn(),
    completeTask: vi.fn(),
  },
}));

vi.mock("../../services/alertService", () => ({ alertService: { getAlertById: vi.fn() } }));
vi.mock("../../services/customerRiskService", () => ({ customerRiskService: { getRiskProfile: vi.fn() } }));

const T = "2026-12-22T06:00:00Z";
const summary = {
  caseId: "CASE-2026-00001", title: "Unusual activity", customerId: "CUS-1", priority: "HIGH", status: "UNDER_INVESTIGATION",
  ownerId: "USR-1", ownerName: "Tester", createdBy: "USR-1", createdByName: "Tester", createdAt: T, updatedAt: T, version: 3,
};
const detail = {
  summary, alerts: [{ id: 1, alertId: "AL-10082", linkedAt: T }], assignments: [], statusChanges: [], notes: [],
  canAssign: true, canAddNote: true,
  allowedTransitions: [{ action: "ESCALATE", toStatus: "ESCALATED", reasonCodes: ["COMPLEX_PATTERN"], rationaleRequired: true }],
};

function Where() {
  return <p data-testid="where">{useLocation().pathname}</p>;
}

function open(route) {
  renderWithAuth(
    <>
      <Routes>
        <Route path="/cases" element={<CaseQueuePage />} />
        <Route path="/investigations" element={<InvestigationListPage />} />
        <Route path="/investigations/:caseId" element={<InvestigationWorkspacePage />} />
        <Route path="/investigations/:caseId/evidence" element={<EvidencePage />} />
      </Routes>
      <Where />
    </>,
    { roles: [ROLES.AML_ANALYST], route },
  );
}

describe("cases", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    caseService.getCases.mockResolvedValue({ data: { content: [summary], totalElements: 1 } });
    caseService.getCase.mockResolvedValue({ data: detail });
    customerRiskService.getRiskProfile.mockResolvedValue({ data: { riskBand: "LOW", riskScore: 12 } });
    caseService.getAssignees.mockResolvedValue({
      data: [{ userId: "USR-1", displayName: "Tester", role: "AML_ANALYST" }, { userId: "USR-102", displayName: "Ira Investigator", role: "SENIOR_INVESTIGATOR" }],
    });
  });

  it("opens a case from an alert with the alert's details filled in", async () => {
    caseService.createCase.mockResolvedValue({ data: detail });
    open("/cases?fromAlert=AL-10082&customerId=CUS-1&priority=HIGH");
    await userEvent.click(await screen.findByRole("button", { name: "Open case" }));
    expect(caseService.createCase).toHaveBeenCalledWith({
      title: "Review of alert AL-10082", priority: "HIGH", alertId: "AL-10082", customerId: "CUS-1",
    });
    expect(await screen.findByRole("heading", { name: "Unusual activity" })).toBeInTheDocument();
    expect(screen.getByTestId("where")).toHaveTextContent("/investigations/CASE-2026-00001");
  });

  it("asks the service for open cases when the link says so", async () => {
    open("/cases?status=OPEN");
    await screen.findByText("CASE-2026-00001");
    const params = caseService.getCases.mock.calls[0][0];
    expect(params.open).toBe(true);
    expect(params).not.toHaveProperty("status");
  });

  it("explains when the alert already has an open case", async () => {
    caseService.createCase.mockRejectedValue(new ApiError({ status: 409, code: "CONFLICT", message: "This record changed." }));
    open("/cases?fromAlert=AL-10082");
    await userEvent.click(await screen.findByRole("button", { name: "Open case" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("already has an open case");
  });

  it("shows the linked alert's explanation and transactions as evidence", async () => {
    alertService.getAlertById.mockResolvedValue({
      data: {
        alert: { alertId: "AL-10082", ruleName: "Possible Structuring", severity: "HIGH" },
        matches: [{ matchId: "m1", explanation: "5 cash deposits within 48 hours." }],
        transactions: [{ transactionId: "TXN-1", transactionTimestamp: T, amount: 49000, currency: "INR", direction: "INCOMING" }],
      },
    });
    open("/investigations/CASE-2026-00001/evidence");
    expect(await screen.findByText("5 cash deposits within 48 hours.")).toBeInTheDocument();
    expect(screen.getByText("TXN-1")).toBeInTheDocument();
    expect(alertService.getAlertById).toHaveBeenCalledWith("AL-10082");
  });

  it("needs a title for a new case", async () => {
    open("/cases");
    await userEvent.click(screen.getByRole("button", { name: "New case" }));
    await userEvent.click(screen.getByRole("button", { name: "Open case" }));
    expect(screen.getByText("Enter a title.")).toBeInTheDocument();
    expect(caseService.createCase).not.toHaveBeenCalled();
  });

  it("lists only the user's own cases under Investigations", async () => {
    open("/investigations");
    expect(await screen.findByText("CASE-2026-00001")).toBeInTheDocument();
    expect(caseService.getCases).toHaveBeenCalledWith(expect.objectContaining({ owner: "me" }));
  });

  it("asks for a reason and rationale before changing status", async () => {
    caseService.changeStatus.mockResolvedValue({
      data: { ...detail, summary: { ...summary, status: "ESCALATED", version: 4 }, allowedTransitions: [] },
    });
    open("/investigations/CASE-2026-00001");
    await userEvent.click(await screen.findByRole("button", { name: "Escalate" }));
    await userEvent.click(screen.getByRole("button", { name: "Confirm" }));
    expect(screen.getByText("Choose a reason.")).toBeInTheDocument();
    expect(caseService.changeStatus).not.toHaveBeenCalled();

    await userEvent.selectOptions(screen.getByLabelText(/Reason/), "COMPLEX_PATTERN");
    await userEvent.type(screen.getByLabelText(/Rationale/), "Several accounts are involved.");
    await userEvent.click(screen.getByRole("button", { name: "Confirm" }));
    expect(caseService.changeStatus).toHaveBeenCalledWith("CASE-2026-00001", {
      toStatus: "ESCALATED", reasonCode: "COMPLEX_PATTERN", rationale: "Several accounts are involved.", version: 3,
    });
    expect(await screen.findByText("Status changed to Escalated.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Escalate" })).not.toBeInTheDocument();
  });

  it("assigns the case to someone other than the current owner", async () => {
    caseService.assign.mockResolvedValue({ data: { ...detail, summary: { ...summary, ownerId: "USR-102", ownerName: "Ira Investigator" } } });
    open("/investigations/CASE-2026-00001");
    await userEvent.click(await screen.findByRole("button", { name: "Reassign" }));
    const select = await screen.findByLabelText("Assign to");
    expect(within(select).queryByText(/Tester/)).not.toBeInTheDocument();
    await userEvent.selectOptions(select, "USR-102");
    await userEvent.click(screen.getByRole("button", { name: "Assign" }));
    expect(caseService.assign).toHaveBeenCalledWith("CASE-2026-00001", { assigneeId: "USR-102", version: 3 });
    expect(await screen.findByText("Case assigned.")).toBeInTheDocument();
  });

  it("adds a note and shows it in the history", async () => {
    caseService.addNote.mockResolvedValue({ data: { ...detail, notes: [{ id: 1, body: "Called the branch.", authorName: "Tester", createdAt: T }] } });
    open("/investigations/CASE-2026-00001");
    await userEvent.type(await screen.findByLabelText("Add a note"), "Called the branch.");
    await userEvent.click(screen.getByRole("button", { name: "Add note" }));
    expect(caseService.addNote).toHaveBeenCalledWith("CASE-2026-00001", "Called the branch.");
    expect(await screen.findByText("Called the branch.", { selector: ".timeline__desc" })).toBeInTheDocument();
    expect(screen.getByLabelText("Add a note")).toHaveValue("");
  });

  it("creates and completes case tasks using the current case version", async () => {
    const withTasks = { ...detail, canManageTasks: true, tasks: [] };
    const task = { id: 8, title: "Check records", dueAt: "2026-12-26T06:00:00Z", completedAt: null };
    caseService.getCase.mockResolvedValue({ data: withTasks });
    caseService.createTask.mockResolvedValue({ data: { ...withTasks, summary: { ...summary, version: 4 }, tasks: [task] } });
    caseService.completeTask.mockResolvedValue({ data: {
      ...withTasks, summary: { ...summary, version: 5 }, tasks: [{ ...task, completedAt: T }],
    } });
    open("/investigations/CASE-2026-00001");
    await userEvent.type(await screen.findByLabelText("Task"), "Check records");
    fireEvent.change(screen.getByLabelText("Due date and time"), { target: { value: "2026-12-26T12:00" } });
    await userEvent.click(screen.getByRole("button", { name: "Add task" }));
    expect(caseService.createTask).toHaveBeenCalledWith("CASE-2026-00001", {
      title: "Check records", dueAt: new Date("2026-12-26T12:00").toISOString(), version: 3,
    });
    await userEvent.click(await screen.findByRole("button", { name: "Complete task" }));
    expect(caseService.completeTask).toHaveBeenCalledWith("CASE-2026-00001", 8, 4);
    expect(await screen.findByText(/Check records.*Completed/)).toBeInTheDocument();
  });

  it("records unverified evidence metadata with the case version", async () => {
    const withEvidence = { ...detail, canAddEvidence: true, alerts: [], evidence: [] };
    caseService.getCase.mockResolvedValue({ data: withEvidence });
    caseService.addEvidence.mockResolvedValue({ data: { ...withEvidence, evidence: [{
      id: 2, fileName: "statement.pdf", externalReference: "DOC-1", verificationStatus: "UNVERIFIED",
      addedByName: "Tester", addedAt: T,
    }] } });
    open("/investigations/CASE-2026-00001/evidence");
    await userEvent.type(await screen.findByLabelText("File name"), "statement.pdf");
    await userEvent.type(screen.getByLabelText("External reference"), "DOC-1");
    await userEvent.type(screen.getByLabelText(/Declared SHA-256/), "a".repeat(64));
    await userEvent.click(screen.getByRole("button", { name: "Record metadata" }));
    expect(caseService.addEvidence).toHaveBeenCalledWith("CASE-2026-00001", {
      fileName: "statement.pdf", externalReference: "DOC-1", declaredSha256: "a".repeat(64), version: 3,
    });
    expect(await screen.findByText(/statement.pdf — DOC-1 — UNVERIFIED/)).toBeInTheDocument();
    expect(screen.getByText(/files are not uploaded or retrieved/)).toBeInTheDocument();
  });

  it("records an independent decision without closing the case", async () => {
    const pending = { ...detail, canRecordDecision: true, decisions: [], summary: { ...summary, status: "PENDING_APPROVAL" } };
    caseService.getCase.mockResolvedValue({ data: pending });
    caseService.recordDecision.mockResolvedValue({ data: { ...pending, canRecordDecision: false, decisions: [{
      id: 1, decision: "NO_FILING", rationale: "No further reporting is required.", decidedByName: "Manager", decidedAt: T,
    }] } });
    open("/investigations/CASE-2026-00001");
    await userEvent.type(await screen.findByLabelText("Rationale (at least 20 characters)"), "No further reporting is required.");
    await userEvent.click(screen.getByRole("button", { name: "Record decision" }));
    expect(caseService.recordDecision).toHaveBeenCalledWith("CASE-2026-00001", {
      decision: "NO_FILING", rationale: "No further reporting is required.", version: 3,
    });
    expect(await screen.findByText(/No further reporting is required/)).toBeInTheDocument();
  });

  it("reloads the case after a conflict so the next attempt uses the current version", async () => {
    caseService.changeStatus.mockRejectedValue(new ApiError({ status: 409, code: "CONFLICT", message: "This record changed." }));
    open("/investigations/CASE-2026-00001");
    await userEvent.click(await screen.findByRole("button", { name: "Escalate" }));
    await userEvent.selectOptions(screen.getByLabelText(/Reason/), "COMPLEX_PATTERN");
    await userEvent.type(screen.getByLabelText(/Rationale/), "Several accounts are involved.");
    caseService.getCase.mockResolvedValue({ data: { ...detail, summary: { ...summary, version: 9 } } });
    await userEvent.click(screen.getByRole("button", { name: "Confirm" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("This record changed.");
    await userEvent.click(screen.getByRole("button", { name: "Confirm" }));
    expect(caseService.changeStatus).toHaveBeenLastCalledWith("CASE-2026-00001", expect.objectContaining({ version: 9 }));
  });
});
