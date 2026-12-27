-- Tests use their own schema, so running them never touches the data in "store".
ALTER SESSION SET CONTAINER = FREEPDB1;
CREATE USER store_test IDENTIFIED BY "local-only" QUOTA UNLIMITED ON users;
GRANT CREATE TABLE, CREATE SEQUENCE, CREATE PROCEDURE, CREATE TRIGGER, CREATE SESSION TO store_test;
