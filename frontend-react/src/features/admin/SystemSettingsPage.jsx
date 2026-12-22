import { PlaceholderScreen } from "../../components/common/PlaceholderScreen";
import { SCREENS } from "../../config/screens";

export function SystemSettingsPage() {
  return <PlaceholderScreen screen={SCREENS.settings} breadcrumbs={[{ label: "Administration" }, { label: "Settings" }]} />;
}
