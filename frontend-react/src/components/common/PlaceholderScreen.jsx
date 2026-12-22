import { PageHeader } from "./PageHeader";

/** Says plainly that a screen from the case study is not built yet, and what it will do. */
export function PlaceholderScreen({ screen, breadcrumbs }) {
  return (
    <section className="page" aria-labelledby="page-title">
      <PageHeader title={screen.title} breadcrumbs={breadcrumbs} />
      <div className="placeholder card">
        <p className="placeholder__tag">Not built yet</p>
        <p>This screen is planned but is not part of the current version. It will cover: {screen.purpose}</p>
      </div>
    </section>
  );
}
