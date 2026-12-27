-- The package specification: what Java, the triggers and plain SQL are allowed to call.
-- Nothing in this package commits. The caller decides whether to keep the work.
CREATE OR REPLACE PACKAGE month_end AS
  c_base_rate   CONSTANT NUMBER := 0.02;
  c_bonus_rate  CONSTANT NUMBER := 0.03;
  c_bonus_above CONSTANT NUMBER := 10000;

  e_no_employee EXCEPTION;
  PRAGMA EXCEPTION_INIT(e_no_employee, -20004);

  -- Sales minus returns for one store and month, open or closed.
  FUNCTION net_sales(p_store VARCHAR2, p_month DATE) RETURN NUMBER;

  -- 2% of the first 10,000 and 3% of the rest. More returns than sales pays nothing.
  FUNCTION commission_on(p_sales NUMBER) RETURN NUMBER DETERMINISTIC;

  -- Fails if the month that p_day falls in has been closed.
  PROCEDURE check_open(p_store_id NUMBER, p_day DATE);

  PROCEDURE close_month(p_store VARCHAR2, p_month DATE);

  -- Closes every store that is still open. Stores that are not ready stay open and are
  -- returned in p_failures as (store, reason).
  PROCEDURE close_all(p_month DATE, p_closed OUT NUMBER, p_failures OUT SYS_REFCURSOR);

  PROCEDURE reopen_month(p_store VARCHAR2, p_month DATE);

  PROCEDURE open_report(p_store VARCHAR2, p_month DATE,
                        p_summary OUT SYS_REFCURSOR, p_staff OUT SYS_REFCURSOR);
END month_end;
/
CREATE OR REPLACE PACKAGE BODY month_end AS

  FUNCTION store_id_of(p_store VARCHAR2) RETURN NUMBER IS
    v_store_id stores.store_id%TYPE;
  BEGIN
    SELECT store_id INTO v_store_id FROM stores WHERE name = p_store;
    RETURN v_store_id;
  EXCEPTION
    WHEN NO_DATA_FOUND THEN
      RAISE_APPLICATION_ERROR(-20001, 'Unknown store: ' || p_store);
  END store_id_of;

  FUNCTION is_closed(p_store_id NUMBER, p_month DATE) RETURN BOOLEAN IS
    v_found NUMBER;
  BEGIN
    SELECT COUNT(*) INTO v_found
    FROM month_end_reports
    WHERE store_id = p_store_id AND report_month = TRUNC(p_month, 'MM');
    RETURN v_found > 0;
  END is_closed;

  -- Waits for sales and expenses that are still being saved, then holds back new ones until the
  -- caller commits. Only one session can hold this lock, so a month cannot be closed twice at once.
  PROCEDURE lock_books IS
  BEGIN
    LOCK TABLE sales, expenses IN SHARE ROW EXCLUSIVE MODE;
  END lock_books;

  FUNCTION net_sales(p_store VARCHAR2, p_month DATE) RETURN NUMBER IS
    v_store_id stores.store_id%TYPE := store_id_of(p_store);
    v_month    DATE := TRUNC(p_month, 'MM');
    v_total    NUMBER;
  BEGIN
    SELECT NVL(SUM(amount), 0) INTO v_total
    FROM sales
    WHERE store_id = v_store_id AND sold_at >= v_month AND sold_at < ADD_MONTHS(v_month, 1);
    RETURN v_total;
  END net_sales;

  FUNCTION commission_on(p_sales NUMBER) RETURN NUMBER DETERMINISTIC IS
  BEGIN
    IF p_sales <= 0 THEN
      RETURN 0;
    ELSIF p_sales <= c_bonus_above THEN
      RETURN ROUND(p_sales * c_base_rate, 2);
    END IF;
    RETURN ROUND(c_bonus_above * c_base_rate + (p_sales - c_bonus_above) * c_bonus_rate, 2);
  END commission_on;

  PROCEDURE check_open(p_store_id NUMBER, p_day DATE) IS
  BEGIN
    IF is_closed(p_store_id, p_day) THEN
      RAISE_APPLICATION_ERROR(-20003, TO_CHAR(p_day, 'YYYY-MM') || ' is already closed for this store');
    END IF;
  END check_open;

  PROCEDURE close_month(p_store VARCHAR2, p_month DATE) IS
    v_store_id   stores.store_id%TYPE := store_id_of(p_store);
    v_month      DATE := TRUNC(p_month, 'MM');
    v_next_month DATE := ADD_MONTHS(v_month, 1);
    v_count      NUMBER;
    v_unassigned NUMBER;
    v_first_sale NUMBER;
    v_expenses   NUMBER;
  BEGIN
    IF v_next_month > SYSDATE THEN
      RAISE_APPLICATION_ERROR(-20002, TO_CHAR(v_month, 'YYYY-MM') || ' has not ended yet');
    END IF;
    lock_books;
    check_open(v_store_id, v_month);

    SELECT COUNT(*),
           COUNT(CASE WHEN employee_id IS NULL THEN 1 END),
           MIN(CASE WHEN employee_id IS NULL THEN sale_id END)
    INTO v_count, v_unassigned, v_first_sale
    FROM sales
    WHERE store_id = v_store_id AND sold_at >= v_month AND sold_at < v_next_month;
    IF v_unassigned > 0 THEN
      RAISE_APPLICATION_ERROR(-20004,
        'Sales with no employee: ' || v_unassigned || ', first is sale ' || v_first_sale);
    END IF;

    SELECT NVL(SUM(amount), 0) INTO v_expenses
    FROM expenses
    WHERE store_id = v_store_id AND spent_on >= v_month AND spent_on < v_next_month;

    INSERT INTO month_end_reports (store_id, report_month, sales_count, revenue, expenses, commission)
    VALUES (v_store_id, v_month, v_count, net_sales(p_store, v_month), v_expenses, 0);

    INSERT INTO month_end_staff (store_id, report_month, employee_id, sales, commission)
    SELECT v_store_id, v_month, employee_id, SUM(amount), commission_on(SUM(amount))
    FROM sales
    WHERE store_id = v_store_id AND sold_at >= v_month AND sold_at < v_next_month
    GROUP BY employee_id;

    -- Added up from the staff rows, so the two tables always agree to the cent.
    UPDATE month_end_reports
    SET commission = (SELECT NVL(SUM(commission), 0) FROM month_end_staff
                      WHERE store_id = v_store_id AND report_month = v_month)
    WHERE store_id = v_store_id AND report_month = v_month;
  END close_month;

  PROCEDURE close_all(p_month DATE, p_closed OUT NUMBER, p_failures OUT SYS_REFCURSOR) IS
    v_month  DATE := TRUNC(p_month, 'MM');
    v_reason VARCHAR2(500);
    v_failed SYS.ODCIVARCHAR2LIST := SYS.ODCIVARCHAR2LIST();
  BEGIN
    p_closed := 0;
    FOR store IN (SELECT name FROM stores s
                  WHERE NOT EXISTS (SELECT 1 FROM month_end_reports r
                                    WHERE r.store_id = s.store_id AND r.report_month = v_month)
                  ORDER BY name) LOOP
      SAVEPOINT before_store;
      BEGIN
        close_month(store.name, v_month);
        p_closed := p_closed + 1;
      EXCEPTION
        -- Only the problem a store can fix itself. Anything else stops the whole run.
        WHEN e_no_employee THEN
          v_reason := SUBSTR(SQLERRM, LENGTH('ORA-20004: ') + 1);
          ROLLBACK TO before_store;
          v_failed.EXTEND;
          v_failed(v_failed.LAST) := store.name || '|' || v_reason;
      END;
    END LOOP;
    OPEN p_failures FOR
      SELECT SUBSTR(COLUMN_VALUE, 1, INSTR(COLUMN_VALUE, '|', -1) - 1) AS store,
             SUBSTR(COLUMN_VALUE, INSTR(COLUMN_VALUE, '|', -1) + 1) AS reason
      FROM TABLE(v_failed);
  END close_all;

  PROCEDURE reopen_month(p_store VARCHAR2, p_month DATE) IS
    v_store_id stores.store_id%TYPE := store_id_of(p_store);
  BEGIN
    -- The staff rows go too, through ON DELETE CASCADE.
    DELETE FROM month_end_reports
    WHERE store_id = v_store_id AND report_month = TRUNC(p_month, 'MM');
    IF SQL%ROWCOUNT = 0 THEN
      RAISE_APPLICATION_ERROR(-20005, TO_CHAR(p_month, 'YYYY-MM') || ' is not closed for ' || p_store);
    END IF;
  END reopen_month;

  PROCEDURE open_report(p_store VARCHAR2, p_month DATE,
                        p_summary OUT SYS_REFCURSOR, p_staff OUT SYS_REFCURSOR) IS
    v_store_id stores.store_id%TYPE := store_id_of(p_store);
    v_month    DATE := TRUNC(p_month, 'MM');
  BEGIN
    IF NOT is_closed(v_store_id, v_month) THEN
      RAISE_APPLICATION_ERROR(-20005, TO_CHAR(v_month, 'YYYY-MM') || ' is not closed for ' || p_store);
    END IF;
    OPEN p_summary FOR
      SELECT r.sales_count, r.revenue, r.expenses, r.commission, r.profit,
             prev.revenue AS previous_revenue
      FROM month_end_reports r
      LEFT JOIN month_end_reports prev
        ON prev.store_id = r.store_id AND prev.report_month = ADD_MONTHS(r.report_month, -1)
      WHERE r.store_id = v_store_id AND r.report_month = v_month;
    OPEN p_staff FOR
      SELECT e.name, m.sales, m.commission
      FROM month_end_staff m
      JOIN employees e ON e.employee_id = m.employee_id
      WHERE m.store_id = v_store_id AND m.report_month = v_month
      ORDER BY m.sales DESC, e.name;
  END open_report;

END month_end;
/
-- Closed months are protected here and not in Java, so no other program can change them either.
-- An update is checked twice: a sale cannot leave a closed month or be moved into one.
CREATE OR REPLACE TRIGGER sales_keep_closed
BEFORE INSERT OR UPDATE OR DELETE ON sales FOR EACH ROW
BEGIN
  IF UPDATING OR DELETING THEN
    month_end.check_open(:OLD.store_id, :OLD.sold_at);
  END IF;
  IF INSERTING OR UPDATING THEN
    month_end.check_open(:NEW.store_id, :NEW.sold_at);
  END IF;
END;
/
CREATE OR REPLACE TRIGGER expenses_keep_closed
BEFORE INSERT OR UPDATE OR DELETE ON expenses FOR EACH ROW
BEGIN
  IF UPDATING OR DELETING THEN
    month_end.check_open(:OLD.store_id, :OLD.spent_on);
  END IF;
  IF INSERTING OR UPDATING THEN
    month_end.check_open(:NEW.store_id, :NEW.spent_on);
  END IF;
END;
/
