import { useState } from "react";
import { Outlet } from "react-router-dom";
import { Header } from "../components/common/Header";
import { Sidebar } from "../components/common/Sidebar";

/**
 * Shared portal frame (§11): header across the top, sidebar on the left, page
 * content in <main>. The role-specific layouts below wrap it so each area can
 * add its own context bar without repeating the frame.
 */
export function AppShell({ area, contextBar }) {
  const [navOpen, setNavOpen] = useState(false);
  return (
    <div className={`app-shell app-shell--${area}`}>
      <a className="skip-link" href="#main-content">
        Skip to main content
      </a>
      <Header navOpen={navOpen} onToggleNav={() => setNavOpen((o) => !o)} />
      <div className="app-shell__body">
        <Sidebar open={navOpen} onNavigate={() => setNavOpen(false)} />
        {navOpen && <div className="sidebar-scrim" onClick={() => setNavOpen(false)} aria-hidden="true" />}
        <main id="main-content" className="app-shell__main" tabIndex={-1}>
          {contextBar}
          <Outlet />
        </main>
      </div>
    </div>
  );
}
