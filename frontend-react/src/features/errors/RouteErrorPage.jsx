import { Link, useRouteError } from "react-router-dom";

// Catches render errors so users never see a stack trace (§17). Details go to
// the console in development only.
export function RouteErrorPage() {
  const error = useRouteError();
  if (import.meta.env.DEV) console.error(error);
  return (
    <section className="page page--narrow" role="alert">
      <h1>Something went wrong</h1>
      <p>This screen could not be displayed. Please try again, or go back to the overview.</p>
      <Link to="/" className="btn btn--secondary">
        Back to overview
      </Link>
    </section>
  );
}
