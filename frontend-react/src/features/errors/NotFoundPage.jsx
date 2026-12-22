import { Link } from "react-router-dom";

export function NotFoundPage() {
  return (
    <section className="page page--narrow" aria-labelledby="nf-title">
      <h1 id="nf-title">Page not found</h1>
      <p>The page does not exist or you do not have access to it.</p>
      <Link to="/" className="btn btn--secondary">
        Back to overview
      </Link>
    </section>
  );
}
