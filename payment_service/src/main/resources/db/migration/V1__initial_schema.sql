CREATE TABLE "users" (
    id            uuid        PRIMARY KEY,
    created_at    timestamptz NOT NULL DEFAULT now(),
    role          text        NOT NULL,
    username      text        NOT NULL,
    password_hash text        NOT NULL,
    is_active     boolean     NOT NULL DEFAULT TRUE,

    CONSTRAINT uq_username UNIQUE (username),
    CONSTRAINT chk_role CHECK (role IN ('CLIENT', 'MERCHANT', 'OPERATOR', 'ADMIN', 'SYSTEM'))
);

CREATE TABLE "wallets" (
    id          uuid          PRIMARY KEY,
    created_at  timestamptz   NOT NULL DEFAULT now(),
    user_id     uuid          REFERENCES users (id),
    type        text          NOT NULL,
    name        text          NOT NULL,
    currency    text          NOT NULL DEFAULT 'EUR',
    balance     numeric(10,2) NOT NULL DEFAULT 0,
    is_active   boolean       NOT NULL DEFAULT TRUE,

    CONSTRAINT uq_wallet_id_user UNIQUE (id, user_id),
    CONSTRAINT chk_wallet_type CHECK (type IN ('MAIN', 'SUB', 'CLEARING'))
);

CREATE TABLE "clients" (
    id                   uuid  PRIMARY KEY REFERENCES users (id),
    first_name           text NOT NULL,
    last_name            text NOT NULL,
    address              text,
    phone_number         text,
    country              text NOT NULL,
    public_key           bytea NOT NULL,
    is_public_key_active boolean NOT NULL DEFAULT TRUE,

    CONSTRAINT uq_public_key UNIQUE (public_key)
);

CREATE TABLE "merchants" (
    id          uuid PRIMARY KEY REFERENCES users (id),
    name        text NOT NULL,
    category    text,
    address     text,
    country     text NOT NULL,
    wallet_id   uuid NOT NULL REFERENCES wallets (id),
    payout_iban text,
    settle_type text NOT NULL,

    CONSTRAINT uq_merchant_id_wallet UNIQUE (id, wallet_id),
    CONSTRAINT fk_merchant_wallet_owner FOREIGN KEY (wallet_id, id) REFERENCES wallets (id, user_id)
);

CREATE TABLE "terminals" (
    id             uuid        PRIMARY KEY,
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    merchant_id    uuid        NOT NULL REFERENCES merchants (id),
    wallet_id      uuid        NOT NULL REFERENCES wallets (id),
    name           text        NOT NULL,
    cert_id        text        NOT NULL,
    is_cert_active boolean NOT NULL DEFAULT TRUE,
    is_active      boolean     NOT NULL DEFAULT TRUE,

    CONSTRAINT uq_cert_id UNIQUE (cert_id),
    CONSTRAINT fk_terminal_merchant_wallet FOREIGN KEY (merchant_id, wallet_id) REFERENCES merchants (id, wallet_id)
);


CREATE TABLE "transactions" (
    id             uuid          PRIMARY KEY,
    created_at     timestamptz   NOT NULL DEFAULT now(),
    updated_at     timestamptz,
    type           text          NOT NULL,
    status         text          NOT NULL,
    ref_id         uuid          REFERENCES transactions (id),
    from_wallet_id uuid          NOT NULL REFERENCES wallets (id),
    to_wallet_id   uuid          NOT NULL REFERENCES wallets (id),
    terminal_id    uuid          REFERENCES terminals (id),
    amount         numeric(10,2) NOT NULL,
    vat_rate       numeric(4,2)  NOT NULL DEFAULT 0,
    currency       text          NOT NULL DEFAULT 'EUR',
    failure_reason text,

    CONSTRAINT chk_transaction_status CHECK (status IN ('PENDING', 'ON_HOLD', 'SUCCESS', 'FAILED', 'CANCELED', 'EXPIRED', 'REVERSED')),
    CONSTRAINT chk_transaction_type CHECK (type IN ('PURCHASE', 'REFUND', 'TRANSFER', 'WITHDRAW', 'TOPUP', 'SETTLE'))
);

CREATE TABLE "transaction_logs" (
    id             uuid        PRIMARY KEY,
    timestamp      timestamptz NOT NULL DEFAULT now(),
    transaction_id uuid        NOT NULL REFERENCES transactions (id),
    from_status    text,
    to_status      text        NOT NULL,
    changed_by     uuid        REFERENCES users (id),
    reason         text
);

CREATE TABLE "ledger" (
    id          uuid          PRIMARY KEY,
    created_at  timestamptz   NOT NULL DEFAULT now(),
    trans_id    uuid          NOT NULL REFERENCES transactions (id),
    wallet_id   uuid          NOT NULL REFERENCES wallets (id),
    amount      numeric(10,2) NOT NULL,
    vat         numeric(10,2) NOT NULL,
    vat_rate    numeric(4,2)  NOT NULL,
    currency    text          NOT NULL
);