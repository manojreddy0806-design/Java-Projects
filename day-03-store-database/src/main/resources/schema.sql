CREATE TABLE IF NOT EXISTS stores (
  store_id INT PRIMARY KEY AUTO_INCREMENT,
  name     VARCHAR(50) NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS products (
  product_id INT PRIMARY KEY AUTO_INCREMENT,
  sku        VARCHAR(20)    NOT NULL UNIQUE,
  name       VARCHAR(100)   NOT NULL,
  price      DECIMAL(10, 2) NOT NULL CHECK (price >= 0)
);

CREATE TABLE IF NOT EXISTS stock (
  store_id   INT NOT NULL,
  product_id INT NOT NULL,
  quantity   INT NOT NULL CHECK (quantity >= 0),
  PRIMARY KEY (store_id, product_id),
  FOREIGN KEY (store_id) REFERENCES stores (store_id),
  FOREIGN KEY (product_id) REFERENCES products (product_id)
);

-- idx_sales_store_time: store first because reports match it exactly, time second because they
-- ask for a range. One store's month is then a single block of the index.
CREATE TABLE IF NOT EXISTS sales (
  sale_id  BIGINT PRIMARY KEY AUTO_INCREMENT,
  store_id INT      NOT NULL,
  sold_at  DATETIME NOT NULL,
  INDEX idx_sales_store_time (store_id, sold_at),
  FOREIGN KEY (store_id) REFERENCES stores (store_id)
);

-- unit_price is copied here so that a later price change does not rewrite old sales.
CREATE TABLE IF NOT EXISTS sale_items (
  sale_id    BIGINT         NOT NULL,
  product_id INT            NOT NULL,
  quantity   INT            NOT NULL CHECK (quantity > 0),
  unit_price DECIMAL(10, 2) NOT NULL,
  PRIMARY KEY (sale_id, product_id),
  FOREIGN KEY (sale_id) REFERENCES sales (sale_id),
  FOREIGN KEY (product_id) REFERENCES products (product_id)
);
