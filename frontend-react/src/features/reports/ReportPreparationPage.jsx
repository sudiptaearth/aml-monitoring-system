import { PlaceholderScreen } from "../../components/common/PlaceholderScreen";
import { SCREENS } from "../../config/screens";

export function ReportPreparationPage() {
  return <PlaceholderScreen screen={SCREENS.reportPreparation} breadcrumbs={[{ label: "Reports", to: "/reports" }, { label: "New report" }]} />;
}
