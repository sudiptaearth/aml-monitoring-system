import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { Route, Routes } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithAuth } from "../../test/renderWithAuth";
import { customerRiskService } from "../../services/customerRiskService";
import { RiskProfilePage } from "./RiskProfilePage";

vi.mock("../../services/customerRiskService", () => ({
  customerRiskService: { search: vi.fn(), getRiskProfile: vi.fn(), getRiskFactors: vi.fn(), startReview: vi.fn(), recordAssessment: vi.fn() },
}));

const customer = {
  customerId: "CUS-10025",
  displayName: "Copperleaf Foods (Demo)",
  customerType: "COMPANY",
  sector: "Wholesale trade",
  riskScore: 68,
  riskBand: "HIGH",
  reviewStatus: "REVIEW_REQUIRED",
  dueDiligenceStatus: "REVIEW_DUE",
  nextReviewDueOn: "2026-12-10",
  assessedAt: "2026-12-22T06:00:00Z",
};

const profile = {
  ...customer,
  methodologyVersion: "RISK-MODEL-1.0",
  onboardedOn: "2024-01-05",
  lastReviewedAt: "2026-09-15T09:00:00Z",
  factors: [
    {
      dimension: "ACCOUNT_BEHAVIOUR",
      weight: 0.2,
      rating: 90,
      contribution: 18.0,
      reasonCode: "ACTIVITY_DEVIATION",
      explanation: "Material deviation from established activity",
    },
  ],
  history: [
    {
      assessmentId: "RA-10025-1",
      assessedAt: "2026-04-26T06:00:00Z",
      assessedBy: "SYSTEM",
      riskScore: 36,
      riskBand: "MEDIUM",
      methodologyVersion: "RISK-MODEL-1.0",
      rationale: "Earlier scheduled assessment",
    },
  ],
};

function renderAt(route, roles = ["AML_ANALYST"]) {
  return renderWithAuth(
    <Routes>
      <Route path="/risk-profiles" element={<RiskProfilePage />} />
      <Route path="/risk-profiles/:customerId" element={<RiskProfilePage />} />
    </Routes>,
    { roles, route },
  );
}

describe("RiskProfilePage", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    customerRiskService.search.mockResolvedValue({ data: { content: [customer], totalElements: 1 } });
    customerRiskService.getRiskProfile.mockResolvedValue({ data: profile });
    customerRiskService.getRiskFactors.mockResolvedValue({ data: [
      { code: "INDIVIDUAL", dimension: "CUSTOMER_PROFILE", explanation: "Individual customer", rating: 15 },
    ] });
  });

  it("lists customers highest risk first and filters on the server", async () => {
    renderAt("/risk-profiles");
    const row = (await screen.findByText("CUS-10025")).closest("tr");
    expect(within(row).getByLabelText("Risk High, score 68")).toBeInTheDocument();
    expect(customerRiskService.search).toHaveBeenCalledWith({ page: 0, size: 20, sort: "riskScore,desc" });

    await userEvent.selectOptions(screen.getByLabelText("Risk rating"), "HIGH");
    await userEvent.click(screen.getByRole("button", { name: "Apply filters" }));
    await waitFor(() =>
      expect(customerRiskService.search).toHaveBeenLastCalledWith(expect.objectContaining({ riskBand: "HIGH" })),
    );
  });

  it("opens a customer and explains the score", async () => {
    renderAt("/risk-profiles");
    await userEvent.click(await screen.findByRole("link", { name: "CUS-10025" }));

    const factors = await screen.findByRole("table", { name: "Risk factors" });
    expect(customerRiskService.getRiskProfile).toHaveBeenCalledWith("CUS-10025");
    expect(within(factors).getByText("ACTIVITY_DEVIATION")).toBeInTheDocument();
    expect(within(factors).getByText("18.00")).toBeInTheDocument();
    expect(screen.getByRole("table", { name: "Assessment history" })).toHaveTextContent("Medium");
  });

  it("shows an error when the profile cannot be loaded", async () => {
    customerRiskService.getRiskProfile.mockRejectedValue(new Error("down"));
    renderAt("/risk-profiles/CUS-404");
    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to load this risk profile");
  });

  it("records selected factors and displays the newly calculated score", async () => {
    customerRiskService.recordAssessment.mockResolvedValue({ data: { ...profile, riskScore: 60, riskBand: "HIGH" } });
    renderAt("/risk-profiles/CUS-10025");
    await userEvent.click(await screen.findByText("Record an assessment"));
    await userEvent.selectOptions(await screen.findByLabelText("Customer profile"), "INDIVIDUAL");
    await userEvent.type(screen.getByLabelText("Assessment rationale"), "Review of supplied data");
    await userEvent.click(screen.getByRole("button", { name: "Calculate and record score" }));
    await waitFor(() => expect(customerRiskService.recordAssessment).toHaveBeenCalledWith("CUS-10025", {
      factors: ["INDIVIDUAL"], rationale: "Review of supplied data",
    }));
    expect(await screen.findByText(/Assessment recorded using/)).toBeInTheDocument();
    expect(screen.getByLabelText(/Risk High, score 60/)).toBeInTheDocument();
  });

  it("does not offer risk changes to fraud analysts", async () => {
    renderAt("/risk-profiles/CUS-10025", ["FRAUD_ANALYST"]);
    await screen.findByText("Current rating");
    expect(screen.queryByText("Record an assessment")).not.toBeInTheDocument();
    expect(customerRiskService.getRiskFactors).not.toHaveBeenCalled();
  });
});
