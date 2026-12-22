import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { RiskBadge, bandForScore } from "./RiskBadge";
import { StatusBadge } from "./StatusBadge";

describe("RiskBadge", () => {
  it("maps illustrative score bands", () => {
    expect(bandForScore(10)).toBe("LOW");
    expect(bandForScore(30)).toBe("MEDIUM");
    expect(bandForScore(68)).toBe("HIGH");
    expect(bandForScore(80)).toBe("VERY_HIGH");
    expect(bandForScore(null)).toBeNull();
  });

  it("gives an accessible label that does not rely on colour", () => {
    render(<RiskBadge band="HIGH" score={68} methodologyVersion="RISK-MODEL-1.3" />);
    expect(screen.getByLabelText("Risk High, score 68, methodology RISK-MODEL-1.3")).toBeInTheDocument();
  });
});

describe("StatusBadge", () => {
  it("labels known case states", () => {
    render(<StatusBadge domain="case" status="PENDING_APPROVAL" />);
    expect(screen.getByText("Pending approval")).toBeInTheDocument();
  });

  it("falls back to a readable label for unknown states", () => {
    render(<StatusBadge domain="case" status="SOMETHING_NEW" />);
    expect(screen.getByText("Something new")).toBeInTheDocument();
  });
});
