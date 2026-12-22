import { Link } from "react-router-dom";
import { useAuth } from "../../hooks/useAuth";

/**
 * Breadcrumb, title and permitted primary actions (§12).
 * actions: [{ label, onClick?, to?, roles?, variant? }] — an action whose
 * `roles` the user lacks is not rendered at all.
 */
export function PageHeader({ title, subtitle, breadcrumbs = [], actions = [] }) {
  const { hasAnyRole } = useAuth();
  const permitted = actions.filter((a) => hasAnyRole(a.roles));

  return (
    <header className="page-header">
      {breadcrumbs.length > 0 && (
        <nav aria-label="Breadcrumb">
          <ol className="breadcrumbs">
            {breadcrumbs.map((crumb, i) => {
              const last = i === breadcrumbs.length - 1;
              return (
                <li key={`${crumb.label}-${i}`}>
                  {crumb.to && !last ? <Link to={crumb.to}>{crumb.label}</Link> : <span aria-current={last ? "page" : undefined}>{crumb.label}</span>}
                </li>
              );
            })}
          </ol>
        </nav>
      )}
      <div className="page-header__row">
        <div>
          <h1 className="page-header__title">{title}</h1>
          {subtitle && <p className="page-header__subtitle">{subtitle}</p>}
        </div>
        {permitted.length > 0 && (
          <div className="page-header__actions">
            {permitted.map((a) =>
              a.to ? (
                <Link key={a.label} to={a.to} className={`btn btn--${a.variant ?? "primary"}`}>
                  {a.label}
                </Link>
              ) : (
                <button key={a.label} type="button" className={`btn btn--${a.variant ?? "primary"}`} onClick={a.onClick}>
                  {a.label}
                </button>
              ),
            )}
          </div>
        )}
      </div>
    </header>
  );
}
