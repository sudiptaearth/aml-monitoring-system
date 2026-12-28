# The main flow

From an incoming transaction to a closed case and, when needed, an approved report. [guide.md](guide.md) walks through the same steps in the portal.

```mermaid
flowchart TD
  T([Transaction arrives]) --> V{Valid?}
  V -- no --> Q[Quarantined with a reason]
  V -- yes --> M{Does a monitoring<br/>rule match?}
  M -- no --> N[Shown as checked: no match]
  M -- yes --> A[Alert raised with an explanation]
  A --> R

  subgraph analyst [Analyst]
    R[Takes the alert, checks the<br/>customer's risk profile]
    R --> S{Still suspicious?}
    S -- no --> F[Closes the alert with a reason]
    S -- yes --> C[Opens a case from the alert]
    C --> I[Investigates: evidence files,<br/>tasks and notes]
    I --> P[Submits for approval]
  end

  subgraph manager [Manager / MLRO]
    P --> D{Agrees?}
    D -- returns it --> I
    D -- yes --> E[Records a decision and closes the case,<br/>the alert closes with it]
    E -. reopens .-> I
  end

  E --> W{Report needed?}
  W -- yes --> Y

  subgraph report [Report, two people]
    Y[Investigator or manager<br/>prepares and validates it] --> Z{Another manager<br/>approves?}
    Z -- returns it --> Y
    Z -- yes --> U[Exported. Submission is recorded,<br/>but nothing is sent to a regulator]
  end

  subgraph rules [Rule change, two people]
    G[Manager or administrator<br/>proposes a threshold] --> H{Someone else<br/>approves?}
    H -- yes --> J[New rule version in force]
    H -- no --> K[Rejected]
  end
  J -.-> M

  F --> L[(Audit trail, read by the auditor)]
  E --> L
  U --> L
  J --> L
```

Every sign-in, assignment, status change, note, task, decision and report step is written to the audit trail, not only the
last steps drawn here.
