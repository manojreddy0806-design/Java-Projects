-- Tests use their own database, so running them never touches the data in "store".
CREATE DATABASE store_test;
GRANT ALL ON store_test.* TO 'store'@'%';
