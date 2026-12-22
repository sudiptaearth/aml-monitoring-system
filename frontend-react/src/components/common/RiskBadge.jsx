// Consistent risk bands (§5). Bands come from the backend; the illustrative
// score ranges below are only used when a score arrives without a band.
const BANDS = {
  LOW: { label: "Low", tone: "risk-low", level: 1 },
  MEDIUM: { label: "Medium", tone: "risk-medium", level: 2 },
  HIGH: { label: "High", tone: "risk-high", level: 3 },
  VERY_HIGH: { label: "Very high", tone: "risk-very-high", level: 4 },
};

export function bandForScore(score) {
  if (score === null || score === undefined || Number.isNaN(Number(score))) return null;
  const s = Number(score);
  if (s >= 80) return "VERY_HIGH";
  if (s >= 60) return "HIGH";
  if (s >= 30) return "MEDIUM";
  return "LOW";
}

/** Shows band text plus a 4-step level marker, so meaning does not rely on colour. */
export function RiskBadge({ band, score, methodologyVersion }) {
  const key = band ?? bandForScore(score);
  const meta = BANDS[key];
  if (!meta) return <span className="badge badge--neutral">Not rated</span>;
  const parts = [`Risk ${meta.label}`];
  if (score !== undefined && score !== null) parts.push(`score ${score}`);
  if (methodologyVersion) parts.push(`methodology ${methodologyVersion}`);
  return (
    <span className={`badge badge--${meta.tone}`} aria-label={parts.join(", ")} title={parts.join(", ")}>
      <span className="risk-level" aria-hidden="true">
        {[1, 2, 3, 4].map((n) => (
          <span key={n} className={n <= meta.level ? "risk-level__bar risk-level__bar--on" : "risk-level__bar"} />
        ))}
      </span>
      {meta.label}
      {score !== undefined && score !== null && <span className="badge__extra">{score}</span>}
    </span>
  );
}
