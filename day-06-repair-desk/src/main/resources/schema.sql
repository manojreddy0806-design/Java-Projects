CREATE TABLE IF NOT EXISTS tickets (
    id        INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer  VARCHAR(80)   NOT NULL,
    phone     VARCHAR(20)   NOT NULL,
    device    VARCHAR(80)   NOT NULL,
    problem   VARCHAR(500)  NOT NULL,
    quote     DECIMAL(6, 2) NOT NULL,
    status    VARCHAR(20)   NOT NULL,
    opened_at TIMESTAMP(0)  NOT NULL
);

-- One row for every step a ticket goes through.
CREATE TABLE IF NOT EXISTS status_changes (
    id         INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ticket_id  INT          NOT NULL REFERENCES tickets (id),
    status     VARCHAR(20)  NOT NULL,
    note       VARCHAR(500) NOT NULL,
    changed_at TIMESTAMP(0) NOT NULL
);
