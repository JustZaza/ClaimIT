# Delivery

## Scope
MVP: one complete claim journey. Out of scope: payments, insurer integrations, machine learning,
automatic decisions, mobile apps.

## Backlog (from the guide's sprint plan)
| Sprint | Goal | State |
|---|---|---|
| 0-4 | Setup, login and roles, policies, claims, staff workflow | Code written |
| 5 | Documents and risk rules | Code written; rules tested |
| 6 | Dashboard, tests, API docs, errors | Code written; full test run outstanding |
| 7 | Deployment and portfolio | Docker files written; deployment and screenshots outstanding |

## Next steps
1. `mvn verify` and fix what it reports.
2. Walk through the demonstration script in the README.
3. Add ownership and role tests for every remaining protected endpoint.

## Known limitations
- No email notifications; customers see status and requests in the app.
- No login rate limiting, password reset or password change.
- Uploads are not scanned for malware.
- A profile created by staff is not linked if that person later registers.
- No data retention or deletion process. Real use needs a POPIA and security review.
- Back up the database and file storage together, and test restoring them.
- Use HTTPS and set `COOKIE_SECURE=true` when deployed.
