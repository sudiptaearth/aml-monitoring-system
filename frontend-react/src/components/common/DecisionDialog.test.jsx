import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { DecisionDialog } from "./DecisionDialog";
import { renderWithAuth } from "../../test/renderWithAuth";
import { ROLES } from "../../config/roles";

const options = [
  { value: "CLOSE", label: "Close — no further action" },
  { value: "ESCALATE", label: "Escalate to MLRO" },
];
const reasonCodes = [{ value: "INVESTIGATION_COMPLETED", label: "Investigation completed" }];

describe("DecisionDialog", () => {
  it("requires a decision, a reason code and a rationale", async () => {
    const onSubmit = vi.fn();
    renderWithAuth(
      <DecisionDialog open options={options} reasonCodes={reasonCodes} requiredRoles={[ROLES.COMPLIANCE_MANAGER]} onSubmit={onSubmit} />,
      { roles: [ROLES.COMPLIANCE_MANAGER] },
    );
    await userEvent.click(screen.getByRole("button", { name: "Record decision" }));
    expect(onSubmit).not.toHaveBeenCalled();
    expect(screen.getByText("Choose a decision.")).toBeInTheDocument();
    expect(screen.getByText(/at least 20 characters/)).toBeInTheDocument();

    await userEvent.click(screen.getByLabelText("Escalate to MLRO"));
    await userEvent.selectOptions(screen.getByLabelText("Reason code"), "INVESTIGATION_COMPLETED");
    await userEvent.type(screen.getByLabelText(/Rationale/), "Pattern matches TM-014 and is unexplained.");
    await userEvent.click(screen.getByRole("button", { name: "Record decision" }));
    expect(onSubmit).toHaveBeenCalledWith({
      decision: "ESCALATE",
      reasonCode: "INVESTIGATION_COMPLETED",
      rationale: "Pattern matches TM-014 and is unexplained.",
    });
  });

  it("does not offer the form to a user without the required role", () => {
    renderWithAuth(
      <DecisionDialog open options={options} requiredRoles={[ROLES.COMPLIANCE_MANAGER]} onSubmit={vi.fn()} />,
      { roles: [ROLES.AUDITOR] },
    );
    expect(screen.getByRole("alert")).toHaveTextContent("You do not have permission");
    expect(screen.queryByRole("button", { name: "Record decision" })).not.toBeInTheDocument();
  });
});
