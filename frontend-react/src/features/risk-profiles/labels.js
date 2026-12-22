export const DILIGENCE_LABELS = { COMPLETE: "Complete", INCOMPLETE: "Incomplete", REVIEW_DUE: "Review overdue" };

export const REVIEW_LABELS = { REVIEW_REQUIRED: "Review required", UP_TO_DATE: "Up to date" };

export const TYPE_LABELS = { INDIVIDUAL: "Individual", COMPANY: "Company" };

export const DIMENSION_LABELS = {
  CUSTOMER_PROFILE: "Customer profile",
  GEOGRAPHY: "Geography",
  PRODUCT_SERVICE: "Products and services",
  EXPECTED_ACTIVITY: "Expected activity",
  SCREENING: "Screening results",
  ACCOUNT_BEHAVIOUR: "Account behaviour",
  DUE_DILIGENCE: "Due-diligence freshness",
};

export const toOptions = (labels) => Object.entries(labels).map(([value, label]) => ({ value, label }));

// Calendar dates carry no time zone, so format them as UTC to avoid shifting by a day.
export function formatDate(value) {
  if (!value) return "—";
  return new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeZone: "UTC" }).format(new Date(`${value}T00:00:00Z`));
}
