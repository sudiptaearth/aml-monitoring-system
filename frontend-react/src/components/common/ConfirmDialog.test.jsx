import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { ConfirmDialog } from "./ConfirmDialog";

describe("ConfirmDialog", () => {
  it("only confirms after the user types the confirmation text", async () => {
    const onConfirm = vi.fn();
    render(<ConfirmDialog open title="Activate rule" message="Activate TM-014 v2?" confirmText="TM-014" onConfirm={onConfirm} />);
    const confirm = screen.getByRole("button", { name: "Confirm" });
    expect(confirm).toBeDisabled();
    await userEvent.type(screen.getByLabelText(/Type/), "TM-014");
    await userEvent.click(confirm);
    expect(onConfirm).toHaveBeenCalledTimes(1);
  });

  it("closes on Escape", async () => {
    const onCancel = vi.fn();
    render(<ConfirmDialog open title="Delete" message="Sure?" onCancel={onCancel} />);
    await userEvent.keyboard("{Escape}");
    expect(onCancel).toHaveBeenCalled();
  });
});
