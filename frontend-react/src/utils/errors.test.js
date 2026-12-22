import { describe, expect, it } from "vitest";
import { render, screen } from "@testing-library/react";
import { createElement } from "react";
import { NOT_AVAILABLE_YET, toApiError } from "./errors";
import { ErrorState } from "../components/common/StateViews";

const httpError = (status, data, headers = {}) => ({ response: { status, data, headers } });

describe("toApiError", () => {
  it("treats a 404 without the error contract as a screen whose backend is not built yet", () => {
    const err = toApiError(httpError(404, { timestamp: "t", status: 404, error: "Not Found", path: "/x" }));
    expect(err.code).toBe(NOT_AVAILABLE_YET);
    expect(err.message).toMatch(/not built yet/);
  });

  it("keeps a real not-found from a service", () => {
    const err = toApiError(httpError(404, { code: "NOT_FOUND", correlationId: "c-1" }));
    expect(err.code).toBe("NOT_FOUND");
    expect(err.message).toBe("The record was not found or you do not have access to it.");
  });

  it("shows one reference when a proxy repeats the correlation header", () => {
    const err = toApiError(httpError(500, {}, { "x-correlation-id": "ui-abc, ui-abc" }));
    expect(err.correlationId).toBe("ui-abc");
  });
});

describe("ErrorState", () => {
  it("renders a calm empty state, without a reference, for features not built yet", () => {
    const err = toApiError(httpError(404, {}, { "x-correlation-id": "ui-abc" }));
    render(createElement(ErrorState, { error: err, title: "Unable to load the overview", onRetry: () => {} }));
    expect(screen.getByText("Not available yet")).toBeTruthy();
    expect(screen.queryByText(/Reference/)).toBeNull();
    expect(screen.queryByRole("alert")).toBeNull();
  });
});
