-- Money is DECIMAL. All timestamps are stored in UTC; incident and policy dates are plain calendar dates.
CREATE TABLE users (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    email         VARCHAR(190) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    enabled       BOOLEAN      NOT NULL,
    CONSTRAINT uq_users_email UNIQUE (email)
);

CREATE TABLE customers (
    id      BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT       NULL,
    name    VARCHAR(120) NOT NULL,
    email   VARCHAR(190) NOT NULL,
    phone   VARCHAR(30)  NULL,
    CONSTRAINT uq_customers_user UNIQUE (user_id),
    CONSTRAINT fk_customers_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE policies (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id    BIGINT        NOT NULL,
    policy_number  VARCHAR(30)   NOT NULL,
    type           VARCHAR(20)   NOT NULL,
    start_date     DATE          NOT NULL,
    end_date       DATE          NOT NULL,
    status         VARCHAR(20)   NOT NULL,
    coverage_limit DECIMAL(14, 2) NOT NULL,
    CONSTRAINT uq_policies_number UNIQUE (policy_number),
    CONSTRAINT fk_policies_customer FOREIGN KEY (customer_id) REFERENCES customers (id)
);

CREATE TABLE claims (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    claim_reference     VARCHAR(20)    NOT NULL,
    customer_id         BIGINT         NOT NULL,
    policy_id           BIGINT         NOT NULL,
    incident_date       DATE           NOT NULL,
    type                VARCHAR(30)    NOT NULL,
    description         VARCHAR(2000)  NOT NULL,
    amount              DECIMAL(14, 2) NOT NULL,
    status              VARCHAR(30)    NOT NULL,
    assigned_officer_id BIGINT         NULL,
    submitted_at        DATETIME(6)    NOT NULL,
    version             BIGINT         NOT NULL,
    CONSTRAINT uq_claims_reference UNIQUE (claim_reference),
    CONSTRAINT fk_claims_customer FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT fk_claims_policy FOREIGN KEY (policy_id) REFERENCES policies (id),
    CONSTRAINT fk_claims_officer FOREIGN KEY (assigned_officer_id) REFERENCES users (id)
);
CREATE INDEX ix_claims_status ON claims (status);
CREATE INDEX ix_claims_customer_incident ON claims (customer_id, incident_date);

CREATE TABLE claim_documents (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    claim_id      BIGINT       NOT NULL,
    storage_key   VARCHAR(60)  NOT NULL,
    original_name VARCHAR(160) NOT NULL,
    content_type  VARCHAR(60)  NOT NULL,
    category      VARCHAR(30)  NOT NULL,
    uploaded_at   DATETIME(6)  NOT NULL,
    review_status VARCHAR(20)  NOT NULL,
    CONSTRAINT uq_documents_key UNIQUE (storage_key),
    CONSTRAINT fk_documents_claim FOREIGN KEY (claim_id) REFERENCES claims (id)
);

CREATE TABLE risk_assessments (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    claim_id        BIGINT      NOT NULL,
    score           INT         NOT NULL,
    risk_level      VARCHAR(10) NOT NULL,
    assessed_at     DATETIME(6) NOT NULL,
    ruleset_version VARCHAR(20) NOT NULL,
    CONSTRAINT fk_assessments_claim FOREIGN KEY (claim_id) REFERENCES claims (id)
);

CREATE TABLE risk_assessment_rules (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    assessment_id BIGINT       NOT NULL,
    rule_code     VARCHAR(40)  NOT NULL,
    outcome       VARCHAR(20)  NOT NULL,
    points        INT          NOT NULL,
    explanation   VARCHAR(1000) NOT NULL,
    CONSTRAINT fk_rules_assessment FOREIGN KEY (assessment_id) REFERENCES risk_assessments (id)
);

CREATE TABLE claim_status_history (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    claim_id   BIGINT        NOT NULL,
    old_status VARCHAR(30)   NULL,
    new_status VARCHAR(30)   NOT NULL,
    changed_by BIGINT        NOT NULL,
    changed_at DATETIME(6)   NOT NULL,
    reason     VARCHAR(1000) NOT NULL,
    CONSTRAINT fk_history_claim FOREIGN KEY (claim_id) REFERENCES claims (id),
    CONSTRAINT fk_history_user FOREIGN KEY (changed_by) REFERENCES users (id)
);

CREATE TABLE claim_notes (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    claim_id   BIGINT        NOT NULL,
    author_id  BIGINT        NOT NULL,
    created_at DATETIME(6)   NOT NULL,
    note       VARCHAR(2000) NOT NULL,
    CONSTRAINT fk_notes_claim FOREIGN KEY (claim_id) REFERENCES claims (id),
    CONSTRAINT fk_notes_user FOREIGN KEY (author_id) REFERENCES users (id)
);

CREATE TABLE audit_logs (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_user_id BIGINT       NOT NULL,
    action        VARCHAR(40)  NOT NULL,
    entity_type   VARCHAR(30)  NOT NULL,
    entity_id     BIGINT       NOT NULL,
    occurred_at   DATETIME(6)  NOT NULL,
    metadata      VARCHAR(500) NULL
);
CREATE INDEX ix_audit_entity ON audit_logs (entity_type, entity_id);
