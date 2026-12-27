import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, expect, it, vi } from "vitest";
import { notificationService } from "../../services/notificationService";
import { caseService } from "../../services/caseService";
import { renderWithAuth } from "../../test/renderWithAuth";
import { NotificationsPage } from "./NotificationsPage";

vi.mock("../../services/notificationService", () => ({
  notificationService: { list: vi.fn(), markRead: vi.fn() },
}));
vi.mock("../../services/caseService", () => ({
  caseService: { getTaskReminders: vi.fn() },
}));

beforeEach(() => {
  vi.resetAllMocks();
  notificationService.list.mockResolvedValue({ data: {
    content: [{ id: 1, caseId: "CASE-1", createdAt: "2026-12-26T01:00:00Z", readAt: null }], totalElements: 1,
  } });
  notificationService.markRead.mockResolvedValue({ data: {} });
  caseService.getTaskReminders.mockResolvedValue({ data: {
    content: [{ id: 2, caseId: "CASE-1", title: "Review documents", dueAt: "2026-12-26T01:00:00Z" }],
    totalElements: 1,
  } });
});

it("shows assignments and marks them read through the service", async () => {
  renderWithAuth(<NotificationsPage />, { roles: ["AML_ANALYST"] });
  expect(await screen.findByRole("link", { name: "Case CASE-1 assigned to you" }))
    .toHaveAttribute("href", "/investigations/CASE-1");
  expect(await screen.findByRole("link", { name: "Review documents" }))
    .toHaveAttribute("href", "/investigations/CASE-1");
  await userEvent.click(screen.getByRole("button", { name: "Mark as read" }));
  await waitFor(() => expect(notificationService.markRead).toHaveBeenCalledWith(1));
  await waitFor(() => expect(notificationService.list).toHaveBeenCalledTimes(2));
});
