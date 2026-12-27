-- Made-up data for January and February 2026. The same every time, so the reports are too.
DECLARE
  v_stores NUMBER;
BEGIN
  SELECT COUNT(*) INTO v_stores FROM stores;
  IF v_stores > 0 THEN
    RAISE_APPLICATION_ERROR(-20010, 'The demo needs an empty database, but this one already has stores');
  END IF;

  INSERT INTO stores (name) VALUES ('Boston');
  INSERT INTO stores (name) VALUES ('Lowell');
  INSERT INTO stores (name) VALUES ('Nashua');

  INSERT INTO employees (store_id, name)
  SELECT s.store_id, d.employee
  FROM stores s
  JOIN (SELECT 'Lowell' AS store, 'Ana' AS employee FROM dual UNION ALL
        SELECT 'Lowell', 'Ben' FROM dual UNION ALL
        SELECT 'Boston', 'Chloe' FROM dual UNION ALL
        SELECT 'Boston', 'Dev' FROM dual UNION ALL
        SELECT 'Nashua', 'Emma' FROM dual) d ON d.store = s.name;

  -- One sale per person per day, for 59 days.
  INSERT INTO sales (store_id, employee_id, sold_at, amount)
  SELECT e.store_id, e.employee_id, DATE '2026-01-01' + d.day + 10 / 24,
         DECODE(e.name, 'Ana', 320, 'Ben', 180, 'Chloe', 280, 'Dev', 240, 200) + MOD(d.day * 37, 200) + 0.99
  FROM employees e
  CROSS JOIN (SELECT LEVEL - 1 AS day FROM dual CONNECT BY LEVEL <= 59) d;

  -- Ana takes back a phone in February.
  INSERT INTO sales (store_id, employee_id, sold_at, amount)
  SELECT store_id, employee_id, DATE '2026-02-10' + 15 / 24, -399.99 FROM employees WHERE name = 'Ana';

  -- Someone in Nashua sold a case without signing in to the till.
  INSERT INTO sales (store_id, sold_at, amount)
  SELECT store_id, DATE '2026-02-20' + 12 / 24, 19.99 FROM stores WHERE name = 'Nashua';

  INSERT INTO expenses (store_id, spent_on, category, amount)
  SELECT s.store_id, m.first_day, c.category, c.amount
  FROM stores s
  CROSS JOIN (SELECT DATE '2026-01-01' AS first_day FROM dual UNION ALL
              SELECT DATE '2026-02-01' FROM dual) m
  CROSS JOIN (SELECT 'Rent' AS category, 2500 AS amount FROM dual UNION ALL
              SELECT 'Power', 310.40 FROM dual) c;
END;
/
