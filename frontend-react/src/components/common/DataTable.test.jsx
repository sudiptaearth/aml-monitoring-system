import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { DataTable } from "./DataTable";

const columns = [
  { key: "id", header: "ID", sortable: true },
  { key: "name", header: "Name" },
];

describe("DataTable", () => {
  it("shows the loading state", () => {
    render(<DataTable columns={columns} rows={[]} rowKey={(r) => r.id} loading />);
    expect(screen.getByRole("status")).toHaveTextContent("Loading records");
  });

  it("shows the empty state", () => {
    render(<DataTable columns={columns} rows={[]} rowKey={(r) => r.id} emptyMessage="Nothing here." />);
    expect(screen.getByText("Nothing here.")).toBeInTheDocument();
  });

  it("shows a safe error with a retry", async () => {
    const onRetry = vi.fn();
    render(
      <DataTable
        columns={columns}
        rows={[]}
        rowKey={(r) => r.id}
        error={{ message: "You do not have permission to do this.", correlationId: "corr-1" }}
        onRetry={onRetry}
      />,
    );
    expect(screen.getByRole("alert")).toHaveTextContent("You do not have permission");
    expect(screen.getByText("corr-1")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Try again" }));
    expect(onRetry).toHaveBeenCalled();
  });

  it("asks the server for the next page and cycles sort direction", async () => {
    const onPageChange = vi.fn();
    const onSortChange = vi.fn();
    const rows = [{ id: "A1", name: "One" }];
    const { rerender } = render(
      <DataTable
        columns={columns}
        rows={rows}
        rowKey={(r) => r.id}
        page={0}
        size={1}
        totalElements={3}
        onPageChange={onPageChange}
        onSortChange={onSortChange}
      />,
    );
    expect(screen.getByText("1–1 of 3")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Previous" })).toBeDisabled();
    await userEvent.click(screen.getByRole("button", { name: "Next" }));
    expect(onPageChange).toHaveBeenCalledWith(1);

    await userEvent.click(screen.getByRole("button", { name: /ID/ }));
    expect(onSortChange).toHaveBeenLastCalledWith({ field: "id", direction: "asc" });

    rerender(
      <DataTable
        columns={columns}
        rows={rows}
        rowKey={(r) => r.id}
        sort={{ field: "id", direction: "asc" }}
        onSortChange={onSortChange}
      />,
    );
    expect(screen.getByRole("columnheader", { name: /ID/ })).toHaveAttribute("aria-sort", "ascending");
    await userEvent.click(screen.getByRole("button", { name: /ID/ }));
    expect(onSortChange).toHaveBeenLastCalledWith({ field: "id", direction: "desc" });
  });
});
