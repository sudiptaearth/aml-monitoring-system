import { useParams } from "react-router-dom";
import { PlaceholderScreen } from "../../components/common/PlaceholderScreen";
import { SCREENS } from "../../config/screens";

export function ReportApprovalPage() {
  const { reportId } = useParams();
  return <PlaceholderScreen screen={SCREENS.reportApproval} breadcrumbs={[{ label: "Reports", to: "/reports" }, { label: reportId }]} />;
}
