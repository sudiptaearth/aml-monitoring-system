# Rule management API

Use the gateway at `http://localhost:8080/api/v1`. `GET /rules` accepts analyst, fraud analyst, investigator,
manager and admin tokens. The write and simulation APIs require a compliance administrator or manager token.
Use **Body > raw > JSON** for requests with bodies. All examples use synthetic data.

## Create a rule draft

**POST** `/rules`

```json
{
  "ruleCode": "TM-NEW",
  "ruleName": "Example high-value rule",
  "description": "Review high-value transactions",
  "ruleType": "HIGH_VALUE",
  "severity": "HIGH",
  "parameters": {
    "thresholds": {"INR": 2000000, "USD": 12000, "EUR": 11000, "AED": 44000}
  },
  "reason": "Review high-value transaction thresholds"
}
```

Returns `201` with version `1` in `DRAFT` status. Rule codes must be unique. Available types are `HIGH_VALUE`,
`STRUCTURING`, and `RAPID_MOVEMENT`; severity is `INFORMATIONAL`, `MEDIUM`, `HIGH`, or `CRITICAL`. Parameters must
match the structure and non-numeric values of an active rule of the selected type. Use `GET /rules` to inspect them.
The reason must be 10–500 characters.

## Create a draft version of an existing rule

**POST** `/rules/TM-001/versions`

```json
{
  "parameters": {
    "thresholds": {"INR": 2000000, "USD": 12000, "EUR": 11000, "AED": 44000}
  },
  "reason": "Review high-value transaction thresholds",
  "saveAsDraft": true
}
```

Returns `201` with the new `DRAFT` version. Only one draft or pending change is allowed per rule.
For compatibility, omitting `saveAsDraft` continues to create a `PENDING_APPROVAL` version immediately.
Parameters must differ from the active version and retain its structure.

## Simulate a draft

**POST** `/rules/TM-NEW/simulate`

```json
{
  "version": 1,
  "dateFrom": "2026-12-01",
  "dateTo": "2026-12-31"
}
```

Returns `200` with the transaction count, match count, not-evaluated count and matches by UTC day. Both dates are
inclusive. The simulation uses stored monitoring history, including neighbouring transactions outside the date range
when a rule's time window requires them. It does not create alerts or alter monitoring results. It does not estimate
false positives: the system has no labelled outcomes for that calculation.

Requests exceeding 10,000 selected transactions, 20,000 history transactions overall, or 250 history transactions
for one customer return `422`; narrow the date range. Only draft versions can be simulated.

## Submit and activate

1. **POST** `/rules/TM-NEW/submit-review` — no body; changes the draft to `PENDING_APPROVAL`.
2. **POST** `/rules/TM-NEW/activate` — no body; a different admin or manager approves and activates the pending version.

Both return `200`. The author cannot activate their own version. Activation immediately applies from the current UTC
date and retires the previous active version, if any. This endpoint combines approval and activation; there is no
separate approved status. The existing `/rules/{ruleCode}/versions/{version}/decision` API still supports approval or
rejection.

Invalid input returns `400`, insufficient permissions `403`, unknown rule/version `404`, invalid state or duplicate
rule code `409`, and oversized simulations `422`.
