CREATE TABLE IF NOT EXISTS stores (
  store_id NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name     VARCHAR2(50) NOT NULL UNIQUE
)
/
CREATE TABLE IF NOT EXISTS employees (
  employee_id NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  store_id    NUMBER       NOT NULL REFERENCES stores,
  name        VARCHAR2(50) NOT NULL,
  UNIQUE (store_id, name),
  UNIQUE (store_id, employee_id)
)
/
-- A return is a sale with a negative amount. employee_id is empty when nobody signed in to the
-- till. The two-column foreign key means a sale can only belong to someone from the same store.
CREATE TABLE IF NOT EXISTS sales (
  sale_id     NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  store_id    NUMBER        NOT NULL REFERENCES stores,
  employee_id NUMBER,
  sold_at     DATE          NOT NULL,
  amount      NUMBER(10, 2) NOT NULL CHECK (amount <> 0),
  FOREIGN KEY (store_id, employee_id) REFERENCES employees (store_id, employee_id)
)
/
CREATE INDEX IF NOT EXISTS idx_sales_store_time ON sales (store_id, sold_at)
/
CREATE TABLE IF NOT EXISTS expenses (
  expense_id NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  store_id   NUMBER        NOT NULL REFERENCES stores,
  spent_on   DATE          NOT NULL,
  category   VARCHAR2(30)  NOT NULL,
  amount     NUMBER(10, 2) NOT NULL CHECK (amount > 0)
)
/
CREATE INDEX IF NOT EXISTS idx_expenses_store_day ON expenses (store_id, spent_on)
/
-- One row per closed month. A month with no row here is still open.
CREATE TABLE IF NOT EXISTS month_end_reports (
  store_id     NUMBER        NOT NULL REFERENCES stores,
  report_month DATE          NOT NULL CHECK (report_month = TRUNC(report_month, 'MM')),
  sales_count  NUMBER        NOT NULL,
  revenue      NUMBER(12, 2) NOT NULL,
  expenses     NUMBER(12, 2) NOT NULL,
  commission   NUMBER(12, 2) NOT NULL,
  profit       NUMBER GENERATED ALWAYS AS (revenue - expenses - commission) VIRTUAL,
  closed_at    DATE DEFAULT SYSDATE NOT NULL,
  PRIMARY KEY (store_id, report_month)
)
/
CREATE TABLE IF NOT EXISTS month_end_staff (
  store_id     NUMBER        NOT NULL,
  report_month DATE          NOT NULL,
  employee_id  NUMBER        NOT NULL REFERENCES employees,
  sales        NUMBER(12, 2) NOT NULL,
  commission   NUMBER(12, 2) NOT NULL,
  PRIMARY KEY (store_id, report_month, employee_id),
  FOREIGN KEY (store_id, report_month) REFERENCES month_end_reports ON DELETE CASCADE
)
/
