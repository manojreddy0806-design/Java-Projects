-- Sample products. Starting the app again leaves their stock as it is.
INSERT INTO products (sku, name, price, stock) VALUES
    ('IP15',    'iPhone 15',         699.00,  20),
    ('PIXEL-9', 'Pixel 9',           599.00,  15),
    ('SM-S24',  'Galaxy S24',        649.00,  12),
    ('CASE',    'Clear case',         19.99, 200),
    ('CHARGER', 'USB-C charger 30W',  24.50, 150)
ON CONFLICT (sku) DO NOTHING;
