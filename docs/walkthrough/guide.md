# Try it yourself

The main flow is one story in four roles. Do the parts in order, because each continues the one before.
[flow.md](flow.md) shows the same flow as a chart, and [walkthrough.mp4](walkthrough.mp4) shows most of it on screen.

**Before you start:** start the stack and load the demo data as described in
[RUNNING.md](../../RUNNING.md#start-it), then open http://localhost:3000. Every user's password is `Demo@2026!`.
Run the commands below from the repository folder.

## 1. Analyst: from transaction to case (`analyst`)

1. **Overview** shows 229 open alerts (5 critical, 5 high, about 219 medium), no cases, and 5,000 transactions, all
   checked, 273 of which matched a rule.
2. Click **Transactions that matched a rule**. Each row says "Rule matched". Click one to see its details.
3. Open **Alerts**, type `TM-002` in Rule and click **Apply filters**. You see 5 *Possible Structuring* alerts. Open
   one. It says in words why it was raised, for example "9 cash deposits between 40,000.00 INR and just under
   50,000.00 INR within 48 hours", with the customer's risk rating and the transactions behind it.
4. Click **Assign**, choose Arjun Analyst, **Assign**. The alert is now "In review" and a **Close alert** button appears.
5. Click **Open case**. The dialog is filled in from the alert. Click **Open case** in it.
6. On the case, **Assign** it to Arjun Analyst, then **Start investigation** and **Confirm**. Add a note. The
   **Evidence** tab shows the alert and its transactions.
7. Click **Submit for approval**, choose a reason and write at least 20 characters. The page says it is waiting for a
   reviewer: you can't close your own case.
8. Go back to **Alerts** and open a `TM-001` alert. **Assign** it to Arjun Analyst, then **Close alert** with an
   outcome and a reason. The reason stays in the alert's history.

## 2. Manager: decide and tune a rule (`mlro`)

1. **Overview** lists the case under "Cases waiting for your approval". Open it and read the history.
2. Click **Close case**, give a reason and a rationale. Then click the linked alert: a second or two later it says
   "Closed with case". (**Reopen case** brings both back.)
3. Open **Rule Management**, click `TM-001`, **Change thresholds**, set INR to `800000`, give a reason and
   **Send for approval**. Version 2 appears as "Pending approval". Click it: you can withdraw it, but not approve it.

## 3. Administrator: approve the rule (`admin`)

1. Open **Rule Management** and click the pending version. Old and new thresholds are shown together. Click
   **Approve**. Version 2 is active and version 1 is retired.
2. The new version applies to transactions dated from today (UTC); older ones keep the version of their own day. To see
   it work, send one transfer of 900,000 INR dated now. The old threshold would have let it pass. On Windows, run this in
   Git Bash or Ubuntu, not in PowerShell:

   ```sh
   TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login -H 'Content-Type: application/json' \
     -d '{"username":"admin","password":"Demo@2026!"}' | sed -E 's/.*"accessToken":"([^"]+)".*/\1/')
   ID=$(date +%s)
   curl -s -w '  HTTP %{http_code}\n' -X POST http://localhost:8080/api/v1/transactions/events \
     -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -H "Idempotency-Key: try-$ID" \
     -d '{"eventId":"try-'$ID'","transactionId":"TXN-TRY-'$ID'","customerId":"CUS-TRY-1",
          "transactionTimestamp":"'$(date -u +%Y-%m-%dT%H:%M:%SZ)'","amount":900000,"currency":"INR",
          "transactionType":"WIRE","channel":"ONLINE","direction":"OUTGOING"}'
   ```

   It prints `HTTP 201`. As `analyst`, filter **Alerts** by Customer `CUS-TRY-1`: the alert says `TM-001 v2`.
3. Open **Users & Roles**. Edit someone's roles or lock an account; both need a reason, and you can't change your own.

## 4. Auditor: check what happened (`auditor`)

1. **Overview** and **Alerts** are read-only: there are no Assign, Close or Open case buttons.
2. Open **Audit Trail**, type your case number (for example `CASE-2026-00001`) in Entity and apply. You see it created,
   assigned, investigated, noted, submitted and closed, with who did each step.
3. Type `TM-001-v2` in Entity for the rule change, or `LOGIN_FAILED` in Action after someone mistypes a password.

## Other things to try

- `investigator` works any case or alert. `fraud` works alerts but not cases. `viewer` sees only the Overview numbers.
- **Risk Profiles** (as `analyst`) lists 500 customers, highest risk first: 75 very high, 59 high, 146 medium, 220 low.
  `CUS-10025` is the case study's sample customer: score 68, with each factor's points and its history.
- Run the generator again: `created 0`, `replayed 5000`. Sending the same event twice never adds a row.
- Five wrong passwords lock an account. Unlock it as `admin` in Users & Roles.
- http://localhost:8761 (Eureka) lists the gateway and the 7 services.
