CREATE TABLE IF NOT EXISTS products (
    sku   varchar(20)   PRIMARY KEY,
    name  varchar(80)   NOT NULL,
    price numeric(7, 2) NOT NULL CHECK (price > 0),
    stock integer       NOT NULL CHECK (stock >= 0)
);

CREATE TABLE IF NOT EXISTS orders (
    id            bigint         GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    reference     varchar(40)    NOT NULL UNIQUE,
    customer_name varchar(80)    NOT NULL,
    email         varchar(120)   NOT NULL,
    status        varchar(10)    NOT NULL CHECK (status IN ('PLACED', 'PACKED', 'SHIPPED', 'CANCELLED')),
    total         numeric(12, 2) NOT NULL,
    placed_at     timestamptz    NOT NULL,
    version       integer        NOT NULL
);

CREATE TABLE IF NOT EXISTS order_lines (
    id         bigint        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id   bigint        NOT NULL REFERENCES orders,
    sku        varchar(20)   NOT NULL REFERENCES products,
    quantity   integer       NOT NULL CHECK (quantity > 0),
    unit_price numeric(7, 2) NOT NULL,
    UNIQUE (order_id, sku) -- also the index for finding the lines of an order
);

-- The list is filtered by these and shows the newest order first.
CREATE INDEX IF NOT EXISTS orders_by_status ON orders (status, id);
CREATE INDEX IF NOT EXISTS orders_by_email ON orders (email, id);
