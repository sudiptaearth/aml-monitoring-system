import { useParams } from "react-router-dom";
import { RiskProfileDetail } from "./RiskProfileDetail";
import { RiskProfileList } from "./RiskProfileList";

// Screen 3 (§12): /risk-profiles lists customers, /risk-profiles/:customerId explains one rating.
export function RiskProfilePage() {
  const { customerId } = useParams();
  return customerId ? <RiskProfileDetail key={customerId} customerId={customerId} /> : <RiskProfileList />;
}
