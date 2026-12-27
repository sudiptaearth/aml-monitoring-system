import { screen } from "@testing-library/react";
import { expect, it, vi } from "vitest";
import { dashboardService } from "../../services/dashboardService";
import { renderWithAuth } from "../../test/renderWithAuth";
import { OperationalAnalyticsPage } from "./OperationalAnalyticsPage";

vi.mock("../../services/dashboardService", () => ({ dashboardService: {
  getSummary: vi.fn(), getAlertAnalytics: vi.fn(), getCaseAnalytics: vi.fn(),
} }));

it("shows real counts and identifies unavailable sections", async () => {
  dashboardService.getSummary.mockResolvedValue({ data: {
    alerts: { total: 17, open: 8, unassigned: 2, linkedToCase: 4, closed: 9 },
    transactions: { total: 100, monitored: 98, matched: 3, waiting: 2, quarantined: 0 },
    unavailableSections: ["cases"],
  } });
  dashboardService.getAlertAnalytics.mockResolvedValue({ data: { daily: [{ date: "2026-12-26", created: 3 }] } });
  dashboardService.getCaseAnalytics.mockResolvedValue({ data: {
    asOf: "2026-12-26T00:00:00Z", ageing: { under7Days: 2, days7To30: 1, days30To90: 0, days90AndOver: 0 },
    daily: [{ date: "2026-12-26", opened: 4, closures: 2 }],
  } });
  renderWithAuth(<OperationalAnalyticsPage />, { roles: ["COMPLIANCE_MANAGER"] });
  expect(await screen.findByText("Some counts are unavailable")).toBeInTheDocument();
  expect(screen.getByText("cases")).toBeInTheDocument();
  expect(screen.getByText("17")).toBeInTheDocument();
  expect(screen.getAllByText("Unavailable").length).toBeGreaterThan(0);
  expect(await screen.findByText("Alert volume by day")).toBeInTheDocument();
  expect(await screen.findByText("Cases opened and closure events per UTC day")).toBeInTheDocument();
  expect(screen.getByText("7 to under 30 days")).toBeInTheDocument();
});
