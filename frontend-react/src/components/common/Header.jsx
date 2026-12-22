import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { useAuth } from "../../hooks/useAuth";
import { ROLE_LABELS } from "../../config/roles";

// Top bar from the §11 wireframe: app name and user menu. The notification bell
// is left out until there are notifications to show.
export function Header({ onToggleNav, navOpen }) {
  const { user, logout } = useAuth();
  const [menuOpen, setMenuOpen] = useState(false);
  const menuRef = useRef(null);

  useEffect(() => {
    if (!menuOpen) return undefined;
    function onClick(e) {
      if (!menuRef.current?.contains(e.target)) setMenuOpen(false);
    }
    function onKey(e) {
      if (e.key === "Escape") setMenuOpen(false);
    }
    document.addEventListener("mousedown", onClick);
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("mousedown", onClick);
      document.removeEventListener("keydown", onKey);
    };
  }, [menuOpen]);

  const roleText = user?.roles?.map((r) => ROLE_LABELS[r] ?? r).join(", ");

  return (
    <header className="app-header">
      <button
        type="button"
        className="app-header__menu-btn"
        aria-label={navOpen ? "Close navigation" : "Open navigation"}
        aria-expanded={navOpen}
        aria-controls="app-sidebar"
        onClick={onToggleNav}
      >
        ☰
      </button>
      <Link to="/" className="app-header__brand">
        Sentinel AML
      </Link>
      <div className="app-header__spacer" />
      <div className="user-menu" ref={menuRef}>
        <button
          type="button"
          className="user-menu__trigger"
          aria-haspopup="menu"
          aria-expanded={menuOpen}
          onClick={() => setMenuOpen((o) => !o)}
        >
          <span className="user-menu__avatar" aria-hidden="true">
            {(user?.displayName ?? user?.username ?? "?").charAt(0).toUpperCase()}
          </span>
          <span className="user-menu__name">{user?.displayName ?? user?.username}</span>
        </button>
        {menuOpen && (
          <div className="user-menu__panel" role="menu">
            <p className="user-menu__roles">{roleText}</p>
            <button type="button" role="menuitem" className="user-menu__item" onClick={logout}>
              Sign out
            </button>
          </div>
        )}
      </div>
    </header>
  );
}
