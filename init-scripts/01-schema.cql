-- Create keyspace if not exists
CREATE KEYSPACE IF NOT EXISTS ordersystem
WITH replication = {
    'class': 'SimpleStrategy',
    'replication_factor': 1
};

-- Use the keyspace
USE ordersystem;

-- Table: customers
-- Simple table with UUID as primary key
CREATE TABLE IF NOT EXISTS customers (
    id UUID PRIMARY KEY,
    name TEXT,
    email TEXT,
    phone TEXT,
    address TEXT,
    city TEXT,
    state TEXT,
    zip_code TEXT
);

-- Create secondary index for email lookups
CREATE INDEX IF NOT EXISTS idx_customers_email ON customers(email);
CREATE INDEX IF NOT EXISTS idx_customers_city ON customers(city);
CREATE INDEX IF NOT EXISTS idx_customers_state ON customers(state);

-- Table: products
-- Simple table with UUID as primary key
CREATE TABLE IF NOT EXISTS products (
    id UUID PRIMARY KEY,
    name TEXT,
    description TEXT,
    price DECIMAL,
    stock INT,
    category TEXT,
    active BOOLEAN
);

-- Create secondary indexes for common queries
CREATE INDEX IF NOT EXISTS idx_products_category ON products(category);
CREATE INDEX IF NOT EXISTS idx_products_active ON products(active);

-- Table: orders
-- Composite primary key optimized for querying by customer
-- Partition key: customer_id (all orders for a customer in same partition)
-- Clustering keys: order_date (for time-series queries), order_id (for uniqueness)
CREATE TABLE IF NOT EXISTS orders (
    customer_id UUID,
    order_date TIMESTAMP,
    order_id UUID,
    status TEXT,
    total_amount DECIMAL,
    shipping_address TEXT,
    payment_method TEXT,
    notes TEXT,
    PRIMARY KEY (customer_id, order_date, order_id)
) WITH CLUSTERING ORDER BY (order_date DESC, order_id ASC);

-- Create secondary index for status lookups
CREATE INDEX IF NOT EXISTS idx_orders_status ON orders(status);

-- Table: order_items
-- Partition key: order_id (all items for an order in same partition)
-- Clustering key: product_id (for uniqueness within order)
CREATE TABLE IF NOT EXISTS order_items (
    order_id UUID,
    product_id UUID,
    product_name TEXT,
    unit_price DECIMAL,
    quantity INT,
    subtotal DECIMAL,
    notes TEXT,
    PRIMARY KEY (order_id, product_id)
);

-- Display created tables
DESCRIBE TABLES;
