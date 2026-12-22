import { Link } from "react-router-dom";

export function AccessDeniedPage() {
  return (
    <section className="page page--narrow" aria-labelledby="denied-title">
      <h1 id="denied-title">Access denied</h1>
      <p>Your role does not include access to this screen. If you need it, ask your Compliance Administrator.</p>
      <Link to="/" className="btn btn--secondary">
        Back to overview
      </Link>
    </section>
  );
}
