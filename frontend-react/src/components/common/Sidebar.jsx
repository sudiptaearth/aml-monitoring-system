import { NavLink } from "react-router-dom";
import { useAuth } from "../../hooks/useAuth";
import { NAV_ITEMS } from "../../config/navigation";

// Left navigation from the §11 wireframe, filtered to the user's roles.
export function Sidebar({ open, onNavigate, items = NAV_ITEMS }) {
  const { hasAnyRole } = useAuth();
  const visible = items.filter((item) => hasAnyRole(item.roles));
  return (
    <nav id="app-sidebar" className={`sidebar${open ? " sidebar--open" : ""}`} aria-label="Main navigation">
      <p className="sidebar__heading">Navigation</p>
      <ul className="sidebar__list">
        {visible.map((item) => (
          <li key={item.to}>
            <NavLink
              to={item.to}
              end={item.end}
              className={({ isActive }) => `sidebar__link${isActive ? " sidebar__link--active" : ""}`}
              onClick={onNavigate}
            >
              {item.label}
            </NavLink>
          </li>
        ))}
      </ul>
    </nav>
  );
}
