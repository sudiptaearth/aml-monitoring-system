# The main flow

From an incoming transaction to a closed case. [RUNNING.md](../RUNNING.md) walks through the same steps in the portal.

```mermaid
flowchart TD
  T([Transaction arrives]) --> V{Valid?}
  V -- no --> Q[Quarantined with a reason]
  V -- yes --> M{Does a monitoring<br/>rule match?}
  M -- no --> N[Shown as checked: no match]
  M -- yes --> A[Alert raised with an explanation]
  A --> R

  subgraph analyst [Analyst]
    R[Takes the alert and reviews it]
    R --> S{Still suspicious?}
    S -- no --> F[Closes the alert with a reason]
    S -- yes --> C[Opens a case from the alert]
    C --> I[Investigates: evidence and notes]
    I --> P[Submits for approval]
  end

  subgraph manager [Manager / MLRO]
    P --> D{Agrees?}
    D -- returns it --> I
    D -- yes --> X[Closes the case,<br/>the alert closes with it]
    X -. reopens .-> I
  end

  subgraph rules [Rule change, two people]
    G[Manager or administrator<br/>proposes a threshold] --> H{Someone else<br/>approves?}
    H -- yes --> J[New rule version in force]
    H -- no --> K[Rejected]
  end
  J -.-> M

  F --> L[(Audit trail, read by the auditor)]
  X --> L
  J --> L
```

Every sign-in, assignment, status change, note and rule decision is written to the audit trail, not only the last steps
drawn here.
