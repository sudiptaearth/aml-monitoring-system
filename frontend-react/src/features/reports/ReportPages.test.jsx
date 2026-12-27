import { fireEvent, screen, waitFor } from "@testing-library/react";
import { Route, Routes } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { reportService } from "../../services/reportService";
import { renderWithAuth } from "../../test/renderWithAuth";
import { ApiError } from "../../utils/errors";
import { ReportApprovalPage } from "./ReportApprovalPage";
import { ReportListPage } from "./ReportListPage";
import { ReportPreparationPage } from "./ReportPreparationPage";

vi.mock("../../services/reportService", () => ({
  reportService: { list: vi.fn(), get: vi.fn(), create: vi.fn(), edit: vi.fn(), transition: vi.fn(), amend: vi.fn(), exportPdf: vi.fn() },
}));

const report = {
  reportId: "RPT-1", title: "Test report", type: "MONITORING", caseId: null,
  narrative: "A narrative long enough to validate.", status: "PENDING_APPROVAL",
  preparedBy: "USR-2", preparedByName: "Preparer", version: 3, history: [],
};

function renderDetail(roles) {
  return renderWithAuth(<Routes><Route path="/reports/:reportId" element={<ReportApprovalPage />} /></Routes>,
    { roles, route: "/reports/RPT-1" });
}

describe("Report pages", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    reportService.get.mockResolvedValue({ data: report });
  });

  it("lists available reports and restricts preparation to preparers", async () => {
    reportService.list.mockResolvedValue({ data: { content: [report], totalElements: 1 } });
    renderWithAuth(<ReportListPage />, { roles: ["AUDITOR"] });
    expect(await screen.findByRole("link", { name: "RPT-1" })).toHaveAttribute("href", "/reports/RPT-1");
    expect(screen.queryByRole("link", { name: "Prepare report" })).not.toBeInTheDocument();
  });

  it("reuses the create key after a network failure", async () => {
    reportService.create.mockRejectedValue(new ApiError({ status: 0, message: "Network failure" }));
    renderWithAuth(<ReportPreparationPage />, { roles: ["SENIOR_INVESTIGATOR"] });
    fireEvent.change(screen.getByLabelText("Report type"), { target: { value: "MONITORING" } });
    fireEvent.change(screen.getByLabelText("Title"), { target: { value: "Monthly report" } });
    fireEvent.change(screen.getByLabelText("Narrative"), { target: { value: "Monitoring results" } });
    fireEvent.click(screen.getByRole("button", { name: "Create draft" }));
    await screen.findByText("Network failure");
    fireEvent.click(screen.getByRole("button", { name: "Create draft" }));
    await waitFor(() => expect(reportService.create).toHaveBeenCalledTimes(2));
    expect(reportService.create.mock.calls[0][1].headers["Idempotency-Key"])
      .toBe(reportService.create.mock.calls[1][1].headers["Idempotency-Key"]);
  });

  it("sends the version when an independent manager approves", async () => {
    reportService.transition.mockResolvedValue({ data: { ...report, status: "APPROVED", version: 4 } });
    renderDetail(["COMPLIANCE_MANAGER"]);
    fireEvent.click(await screen.findByRole("button", { name: "Approve" }));
    await waitFor(() => expect(reportService.transition).toHaveBeenCalledWith("RPT-1", "approve", { version: 3 }));
    expect(await screen.findByText(/no report is sent to a regulator/i)).toBeInTheDocument();
  });

  it("does not offer self-approval", async () => {
    reportService.get.mockResolvedValue({ data: { ...report, preparedBy: "USR-1" } });
    renderDetail(["COMPLIANCE_MANAGER"]);
    await screen.findByText("PENDING APPROVAL");
    expect(screen.queryByRole("button", { name: "Approve" })).not.toBeInTheDocument();
  });

  it("allows auditors to export but not change an approved report", async () => {
    reportService.get.mockResolvedValue({ data: { ...report, status: "APPROVED" } });
    renderDetail(["AUDITOR"]);
    await screen.findByText("APPROVED");
    expect(screen.queryByRole("button", { name: /submission|edit|amend|approve/i })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Export CSV" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Export PDF" })).toBeInTheDocument();
  });

  it("requests and downloads the PDF for an approved report", async () => {
    reportService.get.mockResolvedValue({ data: { ...report, status: "APPROVED" } });
    reportService.exportPdf.mockResolvedValue({ data: new Blob(["pdf"], { type: "application/pdf" }) });
    const createUrl = vi.spyOn(URL, "createObjectURL").mockReturnValue("blob:report");
    const revokeUrl = vi.spyOn(URL, "revokeObjectURL").mockImplementation(() => {});
    const click = vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(() => {});
    try {
      renderDetail(["AUDITOR"]);
      fireEvent.click(await screen.findByRole("button", { name: "Export PDF" }));
      await waitFor(() => expect(reportService.exportPdf).toHaveBeenCalledWith("RPT-1"));
      await waitFor(() => expect(click).toHaveBeenCalled());
      expect(revokeUrl).toHaveBeenCalledWith("blob:report");
    } finally {
      createUrl.mockRestore();
      revokeUrl.mockRestore();
      click.mockRestore();
    }
  });
});
