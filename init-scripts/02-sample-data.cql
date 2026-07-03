-- Sample data for testing
USE ordersystem;

-- Insert sample customers
INSERT INTO customers (id, name, email, phone, address, city, state, zip_code)
VALUES (11111111-1111-1111-1111-111111111111, 'João Silva', 'joao.silva@email.com', '11-98765-4321', 'Rua das Flores, 123', 'São Paulo', 'SP', '01234-567');

INSERT INTO customers (id, name, email, phone, address, city, state, zip_code)
VALUES (22222222-2222-2222-2222-222222222222, 'Maria Santos', 'maria.santos@email.com', '21-98765-4321', 'Av. Atlântica, 456', 'Rio de Janeiro', 'RJ', '22000-000');

INSERT INTO customers (id, name, email, phone, address, city, state, zip_code)
VALUES (33333333-3333-3333-3333-333333333333, 'Pedro Costa', 'pedro.costa@email.com', '31-98765-4321', 'Rua da Bahia, 789', 'Belo Horizonte', 'MG', '30100-000');

-- Insert sample products
INSERT INTO products (id, name, description, price, stock, category, active)
VALUES (44444444-4444-4444-4444-444444444441, 'Notebook Dell', 'Notebook Dell Inspiron 15 - Intel Core i5', 3500.00, 50, 'Eletrônicos', true);

INSERT INTO products (id, name, description, price, stock, category, active)
VALUES (44444444-4444-4444-4444-444444444442, 'Mouse Logitech', 'Mouse sem fio Logitech MX Master 3', 450.00, 200, 'Periféricos', true);

INSERT INTO products (id, name, description, price, stock, category, active)
VALUES (44444444-4444-4444-4444-444444444443, 'Teclado Mecânico', 'Teclado Mecânico RGB Switch Blue', 350.00, 100, 'Periféricos', true);

INSERT INTO products (id, name, description, price, stock, category, active)
VALUES (44444444-4444-4444-4444-444444444444, 'Monitor LG 24"', 'Monitor LG 24" Full HD IPS', 800.00, 75, 'Eletrônicos', true);

INSERT INTO products (id, name, description, price, stock, category, active)
VALUES (44444444-4444-4444-4444-444444444445, 'Webcam Logitech', 'Webcam Logitech C920 Full HD', 550.00, 120, 'Periféricos', true);

-- Display inserted data
SELECT COUNT(*) as customer_count FROM customers;
SELECT COUNT(*) as product_count FROM products;
