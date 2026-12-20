CREATE TABLE IF NOT EXISTS orders (
    id              UUID PRIMARY KEY,
    customer_name   VARCHAR(100) NOT NULL,
    item_name       VARCHAR(150) NOT NULL,
    destination     VARCHAR(200) NOT NULL,
    current_status  VARCHAR(30)  NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS delivery_history (
    id              UUID PRIMARY KEY,
    event_id        UUID         NOT NULL UNIQUE,
    order_id        UUID         NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    previous_status VARCHAR(30),
    new_status      VARCHAR(30)  NOT NULL,
    location_note   VARCHAR(200),
    changed_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_delivery_history_order_time
    ON delivery_history (order_id, changed_at ASC);
