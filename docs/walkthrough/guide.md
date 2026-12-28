# Try it yourself

The main flow is one story in five roles. Do the parts in order, because each continues the one before.
[flow.md](flow.md) shows the same flow as a chart, and [walkthrough.mp4](walkthrough.mp4) shows most of it on screen.

**Before you start:** start the stack and load the demo data as described in
[RUNNING.md](../../RUNNING.md#start-it), then open http://localhost:3000. Every user's password is `Demo@2026!`;
[the full list of users](../../RUNNING.md#demo-users) shows who has which role.
Run the commands below from the repository folder.

**To upload an evidence file** (step 8 below), turn on evidence storage before you start the stack. It is off by default. The
simplest way, for running without Docker and made-up files only, is to set two variables first:

```sh
export FDAML_EVIDENCE_STORAGE_ENABLED=true FDAML_EVIDENCE_STORAGE_TYPE=local
./run-local.sh
```

In PowerShell, use `$env:FDAML_EVIDENCE_STORAGE_ENABLED="true"`, `$env:FDAML_EVIDENCE_STORAGE_TYPE="local"` and
`.\run-local.cmd`. For Docker, see [the deployment guide](../deployment.md#optional-evidence-and-risk-features). Without
storage, skip that step; everything else works.

## 1. Analyst: from transaction to case (`analyst`)

1. **Overview** shows 229 open alerts (5 critical, 5 high, about 219 medium), no cases, and 5,000 transactions, all
   checked, 273 of which matched a rule.
2. Click **Transactions that matched a rule**. Each row says "Rule matched". Click one to see its details.
3. Open **Alerts**, type `TM-002` in Rule and click **Apply filters**. You see 5 *Possible Structuring* alerts. Open
   one. It says in words why it was raised, for example "9 cash deposits between 40,000.00 INR and just under
   50,000.00 INR within 48 hours", with the customer's risk rating and the transactions behind it.
4. Click **Assign**, choose Arjun Analyst, **Assign**. The alert is now "In review" and a **Close alert** button appears.
5. Click the customer number. The risk profile shows each factor behind the score. Open **Record an assessment**, choose
   the factors, give a rationale and click **Calculate and record score**. The server calculates the new score, and the
   earlier one stays in the history.
6. Go back to the alert and click **Open case**. The dialog is filled in from the alert. Click **Open case** in it.
7. On the case, **Assign** it to Arjun Analyst, then **Start investigation** and **Confirm**. Under **Tasks**, add a task
   with a due date.
8. The **Evidence** tab shows the alert and its transactions. Choose a file under **Stored evidence files** and click
   **Upload file**. Uploading again for the same evidence item adds a version. (**Evidence metadata**, below it, only
   records a reference to a file kept elsewhere.)
9. Back on **Workspace**, click **Complete task** and add a note.
10. Click **Submit for approval**, choose a reason and write at least 20 characters. The page says it is waiting for a
    reviewer: you can't close your own case.
11. **Notifications** lists the cases assigned to you, and your open tasks once they are due.
12. Go back to **Alerts** and open a `TM-001` alert. **Assign** it to Arjun Analyst, then **Close alert** with an
    outcome and a reason. The reason stays in the alert's history.

## 2. Manager: decide on the case (`mlro`)

1. **Overview** lists the case under "Cases waiting for your approval". Open it and read the history.
2. Under **Record independent decision**, choose *Report review needed*, write at least 20 characters and click **Record
   decision**. This doesn't close the case.
3. Click **Close case**, give a reason and a rationale. Then click the linked alert: a second or two later it says
   "Closed with case". (**Reopen case** brings both back.)

## 3. The report: two people (`investigator`, then `mlro`)

1. As `investigator`, open **Reports** and click **Prepare report**. Choose the type *REGULATORY*, enter the number of the
   closed case, a title and a narrative, and click **Create draft**.
2. Click **Validate**, then **Submit for review**. Whoever prepared a report can't approve it.
3. As `mlro`, open the report from **Reports** and click **Approve**, or return it with a reason.
4. **Export PDF** and **Export CSV** are available once it is approved.
5. Enter any reference and click **Record submission**, then do the same for the acknowledgement. Both are simulated:
   nothing is sent to a regulator.

## 4. Changing a rule: two people (`mlro`, then `admin`)

1. As `mlro`, open **Rule Management**, click `TM-001`, **Change thresholds**, set INR to `800000`, give a reason and
   **Send for approval**. Version 2 appears as "Pending approval". Click it: you can withdraw it, but not approve it.
2. As `admin`, open **Rule Management** and click the pending version. Old and new thresholds are shown together. Click
   **Approve**. Version 2 is active and version 1 is retired.
3. The new version applies to transactions dated from today (UTC); older ones keep the version of their own day. To see
   it work, send one transfer of 900,000 INR dated now. The old threshold would have let it pass. From
   the repository folder:

   ```sh
   ./run.sh demo-data --transfer 900000
   ```

   On Windows that is `.\run.cmd demo-data --transfer 900000`, or `.\run-local.cmd demo-data --transfer 900000` if you
   run without Docker.

   It prints `HTTP 201`. As `analyst`, filter **Alerts** by Customer `CUS-TRY-1`: the alert says `TM-001 v2`.
4. Open **Users & Roles**. Edit someone's roles or lock an account; both need a reason, and you can't change your own.

## 5. Auditor: check what happened (`auditor`)

1. **Overview** and **Alerts** are read-only: there are no Assign, Close or Open case buttons.
2. **Operational Analytics** shows the workload, alerts and cases per day, and how long open cases have waited.
   **Reports** lists approved reports, which the auditor can export.
3. Open **Audit Trail**, type your case number (for example `CASE-2026-00001`) in Entity and apply. You see it created,
   assigned, investigated, noted, submitted, decided and closed, with who did each step.
4. Type `TM-001-v2` in Entity for the rule change, or `LOGIN_FAILED` in Action after someone mistypes a password.

## Other things to try

- `investigator` works any case or alert. `fraud` works alerts but not cases. `viewer` sees only the Overview numbers.
- **Risk Profiles** (as `analyst`) lists 500 customers, highest risk first: 75 very high, 59 high, 146 medium, 220 low.
  `CUS-10025` is the case study's sample customer: score 68, with each factor's points and its history.
- Run the generator again: `created 0`, `replayed 5000`. Sending the same event twice never adds a row.
- Five wrong passwords lock an account. Unlock it as `admin` in Users & Roles.
- http://localhost:8761 (Eureka) lists the gateway and the 8 services.
