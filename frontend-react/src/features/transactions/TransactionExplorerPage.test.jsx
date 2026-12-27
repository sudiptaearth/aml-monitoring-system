import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithAuth } from "../../test/renderWithAuth";
import { TransactionExplorerPage } from "./TransactionExplorerPage";
import { transactionService } from "../../services/transactionService";

vi.mock("../../services/transactionService", () => ({
  transactionService: { search: vi.fn(), getMonitoring: vi.fn() },
}));

const page = {
  content: [
    {
      transactionId: "TXN-42000002",
      sourceEventId: "demo-42-000002",
      customerId: "CUS-10025",
      transactionTimestamp: "2026-10-24T01:15:00Z",
      amount: 185000.0,
      currency: "INR",
      transactionType: "TRANSFER",
      channel: "ONLINE",
      direction: "OUTGOING",
      processingStatus: "MONITORING_PENDING",
      ingestedAt: "2026-12-21T10:00:00Z",
      correlationId: "demo-gen-demo-42-000002",
      monitoringOutcome: null,
    },
  ],
  totalElements: 1,
  number: 0,
  size: 20,
};

describe("TransactionExplorerPage", () => {
  beforeEach(() => {
    transactionService.search.mockReset();
    transactionService.search.mockResolvedValue({ data: page });
    transactionService.getMonitoring.mockReset();
    transactionService.getMonitoring.mockResolvedValue({ data: { outcome: "NO_MATCH", rulesEvaluated: "TM-001 v1", matches: [] } });
  });

  it("loads the newest transactions first and shows their status", async () => {
    renderWithAuth(<TransactionExplorerPage />, { roles: ["AML_ANALYST"] });

    expect(await screen.findByText("TXN-42000002")).toBeInTheDocument();
    const row = screen.getByText("TXN-42000002").closest("tr");
    expect(within(row).getByText("Monitoring pending")).toBeInTheDocument();
    expect(transactionService.search).toHaveBeenCalledWith(
      expect.objectContaining({ page: 0, size: 20, sort: "transactionTimestamp,desc" }),
    );
  });

  it("sends the filters to the server and resets to the first page", async () => {
    const user = userEvent.setup();
    renderWithAuth(<TransactionExplorerPage />, { roles: ["AML_ANALYST"] });
    await screen.findByText("TXN-42000002");

    await user.type(screen.getByLabelText("Customer"), "CUS-10025");
    await user.type(screen.getByLabelText("Amount from"), "1000");
    await user.selectOptions(screen.getByLabelText("Direction"), "OUTGOING");
    await user.click(screen.getByRole("button", { name: "Apply filters" }));

    await waitFor(() =>
      expect(transactionService.search).toHaveBeenLastCalledWith(
        expect.objectContaining({ page: 0, customerId: "CUS-10025", amountMin: "1000", direction: "OUTGOING" }),
      ),
    );
  });

  it("refuses an amount that is not a plain number", async () => {
    const user = userEvent.setup();
    renderWithAuth(<TransactionExplorerPage />, { roles: ["AML_ANALYST"] });
    await screen.findByText("TXN-42000002");
    const calls = transactionService.search.mock.calls.length;

    await user.type(screen.getByLabelText("Amount to"), "lots");
    await user.click(screen.getByRole("button", { name: "Apply filters" }));

    expect(screen.getByRole("alert")).toHaveTextContent("Amounts must be plain numbers");
    expect(transactionService.search).toHaveBeenCalledTimes(calls);
  });

  it("opens the details of a transaction", async () => {
    const user = userEvent.setup();
    renderWithAuth(<TransactionExplorerPage />, { roles: ["AML_ANALYST"] });

    await user.click(await screen.findByText("TXN-42000002"));

    const dialog = screen.getByRole("dialog", { name: "Transaction TXN-42000002" });
    expect(within(dialog).getByText("demo-42-000002")).toBeInTheDocument();
    expect(within(dialog).getByText("TRANSFER · ONLINE")).toBeInTheDocument();
    expect(await within(dialog).findByText("Outcome: Checked: no match")).toBeInTheDocument();
    expect(transactionService.getMonitoring).toHaveBeenCalledWith("TXN-42000002");
  });

  it("shows matched rules and explanations returned by monitoring", async () => {
    transactionService.getMonitoring.mockResolvedValue({ data: {
      outcome: "MATCHED", rulesEvaluated: "TM-001 v1", warnings: null,
      matches: [{ matchId: "M1", ruleCode: "TM-001", ruleVersion: 1, ruleName: "High Value", explanation: "Amount exceeded threshold", reasonCode: "HIGH_VALUE", severity: "HIGH" }],
    } });
    renderWithAuth(<TransactionExplorerPage />, { roles: ["AML_ANALYST"] });
    await userEvent.click(await screen.findByText("TXN-42000002"));
    expect(await screen.findByText("Amount exceeded threshold")).toBeInTheDocument();
  });

  it("shows a safe error when the service refuses", async () => {
    transactionService.search.mockRejectedValue({
      response: { status: 403, data: { code: "FORBIDDEN", message: "internal detail", correlationId: "corr-9" } },
    });
    renderWithAuth(<TransactionExplorerPage />, { roles: ["AML_ANALYST"] });

    expect(await screen.findByText("You do not have permission to do this.")).toBeInTheDocument();
    expect(screen.queryByText("internal detail")).not.toBeInTheDocument();
    expect(screen.getByText("corr-9")).toBeInTheDocument();
  });
});
