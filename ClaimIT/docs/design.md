# Design

A layered monolith: controller, service, repository, MySQL. Rules with no framework dependency live in `domain`.

```mermaid
flowchart LR
  UI[Browser] --> C[Controllers + Spring Security] --> S[Services] --> R[Repositories] --> DB[(MySQL)]
  S --> D[Domain: workflow, eligibility, risk rules]
  S --> F[Private file storage]
```

```mermaid
erDiagram
  users ||--o| customers : "signs in as"
  customers ||--o{ policies : holds
  customers ||--o{ claims : submits
  policies ||--o{ claims : covers
  claims ||--o{ claim_documents : has
  claims ||--o{ claim_status_history : has
  claims ||--o{ claim_notes : has
  claims ||--o{ risk_assessments : has
  risk_assessments ||--|{ risk_assessment_rules : contains
  users ||--o{ claims : "is assigned"
```

`audit_logs` records actor, action and entity.

## Lifecycle

```mermaid
stateDiagram-v2
  [*] --> SUBMITTED
  SUBMITTED --> UNDER_REVIEW : manager assigns
  UNDER_REVIEW --> MORE_INFO_REQUIRED
  MORE_INFO_REQUIRED --> UNDER_REVIEW : customer replies
  UNDER_REVIEW --> ESCALATED
  ESCALATED --> UNDER_REVIEW : manager
  ESCALATED --> APPROVED : manager
  ESCALATED --> REJECTED : manager
  UNDER_REVIEW --> APPROVED
  UNDER_REVIEW --> REJECTED
  APPROVED --> CLOSED
  REJECTED --> CLOSED
```

## Access

- Customers see only their own claims. Escalation, officer, risk data and notes are hidden from them.
- Officers see claims assigned to them. Managers see all claims.
- Administrators manage staff and records, not claims.

## Risk rules (version 2026.12-1)

| Code | Points | Triggers when |
|---|---|---|
| CLAIM_FREQUENCY | 25 | 2+ other claims by the customer in 90 days |
| POLICY_TIMING | 30 | Incident within the first 30 days of the policy |
| POSSIBLE_DUPLICATE | 40 | Same policy and type, incident dates within 2 days |
| HIGH_AMOUNT | 20 | Amount above 80% of the coverage limit |
| MISSING_EVIDENCE | 10 | Required document absent (not scored at first submission) |

Bands: Low 0-24, Medium 25-49, High 50-100 (capped at 100). Claims counted as duplicates are not counted
again for frequency. Settings are in `Risk.Settings`; change the version when you change a value.
Only earlier claims are considered. All values are illustrative.

## Conventions

Money is DECIMAL. Timestamps are stored in UTC. "Today" follows Africa/Johannesburg.

## Differences from the guide

- `CustomerService` and `PolicyService` are combined in `RecordsService`; assignment is in `ClaimService`.
- Entity mapping is done in the DTOs, so there is no `mapper` package. Enums are in `domain`.
- Rule results store an outcome (triggered, not triggered, not evaluated) instead of a true/false flag.
- A `claim_notes` table was added for investigation findings.
