# Dashboard summary API

The summary brings together existing alert, case and transaction counts. It does not count
compliance reports. Reports have their own workflow and list; see the [compliance reporting API](compliance-reporting-api.md).

## Test in Postman

1. Start the updated project and log in using the identity API.
2. Send **GET** `http://localhost:8080/api/v1/dashboard/summary`.
3. Under **Authorization**, select **Bearer Token** and enter the login `accessToken`.
4. No request body is required.

Example response for an AML analyst:

```json
{
  "alerts": {
    "total": 10,
    "open": 3,
    "unassigned": 1,
    "linkedToCase": 4,
    "closed": 7,
    "openBySeverity": { "HIGH": 2 }
  },
  "cases": {
    "open": 2,
    "unassigned": 1,
    "pendingApproval": 0,
    "closed": 4,
    "mine": 1
  },
  "transactions": {
    "total": 20,
    "monitored": 18,
    "matched": 2,
    "waiting": 1,
    "quarantined": 1
  },
  "unavailableSections": []
}
```

The numbers above are illustrative. Case counts for AML analysts without a reviewer role include only cases they can
access; other authorized case-summary roles receive the case service's existing scope. Users with only the fraud
analyst role do not receive a `cases` section.
The seven portal roles can access this API. Missing or invalid tokens receive 401; other roles receive 403.

If a dependency is unavailable or returns invalid data, the API responds with the available sections and lists each
unavailable section by name in `unavailableSections`. The unavailable section is omitted, never replaced with zeros.
An omitted section not listed there is excluded by role. A successful response can therefore be partial: callers must
check `unavailableSections`. The API does not include monitoring-service or compliance-report metrics.

Each downstream dashboard call has its own circuit breaker. If repeated failures open one, its section remains
unavailable until the 30-second wait has elapsed and recovery calls succeed; the other sections remain independent.
