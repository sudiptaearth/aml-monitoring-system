import { Link } from "react-router-dom";
import { ROLE_GROUPS } from "../../config/roles";
import { useApiQuery } from "../../hooks/useApiQuery";
import { useAuth } from "../../hooks/useAuth";
import { customerRiskService } from "../../services/customerRiskService";
import { RiskBadge } from "./RiskBadge";

/** A customer's current risk rating, linking to the full profile. Roles that can't open profiles see only the ID. */
export function CustomerRisk({ customerId }) {
  const { hasAnyRole } = useAuth();
  const allowed = !!customerId && hasAnyRole(ROLE_GROUPS.ANALYSTS);
  const { data, error } = useApiQuery(() => customerRiskService.getRiskProfile(customerId), [customerId], { enabled: allowed });

  if (!customerId) return "—";
  if (!allowed) return customerId;
  return (
    <>
      <Link to={`/risk-profiles/${encodeURIComponent(customerId)}`}>{customerId}</Link>{" "}
      {data && <RiskBadge band={data.riskBand} score={data.riskScore} />}
      {error && <span className="muted">{error.status === 404 ? "Not rated" : "Risk rating unavailable"}</span>}
    </>
  );
}
