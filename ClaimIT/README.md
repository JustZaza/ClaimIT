# InsureFlow

Insurance claims management with explainable fraud-risk indicators. A portfolio project built from the
InsureFlow system design guide (December 2026). Java 17+, Spring Boot 4.1, MySQL 8, HTML/CSS/JavaScript.

**A risk score is decision support only.** It is not proof or a probability of fraud and never changes a claim.
Use synthetic data only. This is not a certified or production-compliant system.

## Verification status

| Part | Status |
|---|---|
| Risk rules, claim workflow, policy eligibility (plain Java) | 10 unit tests pass |
| Database schema | Loads into MySQL 8.0 |
| Browser screens | Checked against a stubbed API, not the real backend |
| Spring Boot application and integration test | **Not yet compiled or run** (Maven Central was unavailable where it was written) |

Run `mvn verify` first. Expect that some compile or startup errors may need fixing.

## Run with Docker

    cp .env.example .env      # then edit the passwords
    docker compose up --build

Open http://localhost:8080.

## Run without Docker

Needs JDK 17+, Maven and MySQL 8. Create the database and user:

    CREATE DATABASE insureflow;
    CREATE USER 'insureflow'@'localhost' IDENTIFIED BY 'your-password';
    GRANT ALL ON insureflow.* TO 'insureflow'@'localhost';

Then (macOS/Linux):

    export DB_PASSWORD=your-password
    mvn spring-boot:run -Dspring-boot.run.profiles=demo

In PowerShell use `$env:DB_PASSWORD="your-password"` and quote the `-D...` argument.

## Demo accounts (`demo` profile only)

Password: `Demo-Pass-123!` unless you set `DEMO_PASSWORD`.

| Email | Role |
|---|---|
| thandi@demo.test, sipho@demo.test | Customer |
| officer@demo.test | Claims officer |
| manager@demo.test | Claims manager |
| admin@demo.test | Administrator |

## Demonstration script

1. Sign in as Sipho. Submit a motor accident claim on MOT-2001 dated today for R150 000.
2. Sign in as the manager and assign it to the officer. The score should be 60 (High): early in the policy 30,
   large amount 20, no photo 10.
3. Sign in as Sipho and upload a photo.
4. Sign in as the officer, run the assessment again (score 50) and escalate.
5. Sign in as the manager, approve with a reason, and open the dashboard.

API documentation is at `/swagger-ui/index.html` after signing in.

More: [design](docs/design.md), [delivery plan and limitations](docs/delivery.md).
