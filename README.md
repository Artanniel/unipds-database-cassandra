# 🗄️ OrderSystem + ⚡ Apache Cassandra (NoSQL)

> Projeto acadêmico focado em **alta disponibilidade, escalabilidade linear e modelagem orientada a queries**. Demonstra o uso avançado do **Spring Data Cassandra** para persistência NoSQL distribuída e orientada a colunas. Tudo isso gerenciado por uma interface administrativa super moderna!

---

## 📋 Sobre o Projeto

> 💡 **Nota de Créditos:** Este repositório é baseado no projeto base original do professor **Rambo**. O desenvolvedor **Artanniel Fortes** realizou adaptações e evoluções arquiteturais no sistema, incluindo a migração e mapeamento avançado para o **Apache Cassandra**, orquestração de infraestrutura via Podman Compose e o desenvolvimento integral do Dashboard administrativo em Glassmorphism.

O **OrderSystem Cassandra** é uma aplicação Spring Boot que modela um sistema de pedidos estruturado em torno da robustez do Apache Cassandra. O grande diferencial desta versão é a **Modelagem Orientada a Queries (Query-first Data Modeling)**, permitindo acesso hiper-rápido aos dados com particionamento inteligente e chaves compostas.

Para facilitar os testes e o entendimento da persistência, a aplicação conta com:
1. **🎨 Dashboard Visual Premium:** Interface nativa com estilo *Glassmorphism* para interagir com os dados no Cassandra em tempo real.
2. **📖 Swagger UI:** Documentação autogerada da API para exploração dos endpoints interativos.

---

## 🛠️ Tecnologias Utilizadas

| Tecnologia | Papel |
|---|---|
| ☕ **Java 21** | Linguagem base |
| 🍃 **Spring Boot 3.5.x** | Framework da aplicação |
| ⚡ **Apache Cassandra 5.0** | Banco de Dados NoSQL Distribuído |
| 🚀 **Spring Data Cassandra** | Integração e Mapeamento de Queries |
| 🐳 **Podman Compose** | Orquestração de Containers (Cluster) |
| 🎨 **Tailwind CSS + JS** | Frontend do Dashboard Visual |
| 📖 **Springdoc OpenAPI** | Documentação Swagger |

---

## 🏛️ Nova Arquitetura de UI e APIs

### 🎨 1. Dashboard Glassmorphism (Cassandra Database Monitor)
Criamos um dashboard visual injetado diretamente na pasta estática do projeto para testar o comportamento da persistência distribuída.
- **Onde acessar:** `http://localhost:8080/index.html` (com a aplicação rodando).
- **O que faz:** Monitora requisições REST para que você possa analisar a altíssima velocidade de leitura do Cassandra e interagir com o inventário.

### 📖 2. Documentação Automática (Swagger)
Todo o mapeamento da API foi automatizado usando o `springdoc-openapi-starter-webmvc-ui`.
- **Onde acessar:** `http://localhost:8080/swagger-ui.html`

---

## Estrutura do Projeto


```
src/main/java/br/com/unipds/ordersystemcassandra/
├── model/
│   ├── Customer.java             # Tabela de clientes
│   ├── Product.java              # Tabela de produtos
│   ├── Order.java                # Tabela de pedidos (chave composta)
│   └── OrderItem.java            # Tabela de itens do pedido
├── repository/
│   ├── CustomerRepository.java   # Queries para clientes
│   ├── ProductRepository.java    # Queries para produtos
│   ├── OrderRepository.java      # Queries para pedidos
│   └── OrderItemRepository.java  # Queries para itens
├── service/
│   ├── CustomerService.java      # Lógica de negócio de clientes
│   ├── ProductService.java       # Lógica de negócio de produtos
│   └── OrderService.java         # Lógica de negócio de pedidos
├── controller/
│   ├── CustomerController.java   # API REST de clientes
│   ├── ProductController.java    # API REST de produtos
│   └── OrderController.java      # API REST de pedidos
└── dto/
    ├── CreateOrderRequest.java   # DTO para criação de pedido
    └── OrderItemRequest.java     # DTO para item de pedido
```

## Modelagem Orientada a Queries do Cassandra

**Conceito Demonstrado: QUERY-FIRST DATA MODELING**

No modelo relacional (MySQL), modelamos entidades normalizadas e depois criamos queries. No Cassandra, **modelamos as tabelas baseadas nas queries que precisamos executar**.

### Diferenças Fundamentais

| Aspecto | MySQL/Relacional | Cassandra |
|---------|------------------|-----------|
| **Modelagem** | Normalizada (evita duplicação) | Denormalizada (duplicação intencional) |
| **Chave Primária** | ID único auto-incremento | Partition Key + Clustering Keys |
| **Relacionamentos** | Foreign Keys + JOINs | Sem JOINs (dados duplicados) |
| **Queries** | Flexíveis (qualquer WHERE) | Restritas (sempre usar partition key) |
| **Ordenação** | ORDER BY em qualquer coluna | Apenas por clustering keys |
| **Escalabilidade** | Vertical (mais recursos) | Horizontal (adicionar nós) |
| **Transações** | ACID completo | Eventual consistency (tunável) |

## Schema e Conceitos do Cassandra

### 1. Customer (Cliente)

```cql
CREATE TABLE customers (
    id uuid PRIMARY KEY,
    name text,
    email text,
    phone text,
    address text,
    city text,
    state text,
    zip_code text
);

CREATE INDEX ON customers (email);
CREATE INDEX ON customers (city);
CREATE INDEX ON customers (state);
```

**Conceito:** Tabela simples com partition key única (`id`).

- **Partition Key:** `id` - Cada cliente fica em uma partição diferente
- **Índices Secundários:** Email, cidade e estado para buscas alternativas
- **Uso:** Buscar cliente por ID é muito rápido (single partition)

### 2. Product (Produto)

```cql
CREATE TABLE products (
    id uuid PRIMARY KEY,
    name text,
    description text,
    price decimal,
    stock int,
    category text,
    active boolean
);

CREATE INDEX ON products (category);
CREATE INDEX ON products (active);
```

**Conceito:** Catálogo de produtos com índices para filtros comuns.

- **Partition Key:** `id` - Cada produto em partição separada
- **Índices:** Categoria e status ativo para filtros
- **Uso:** Buscar produtos por categoria ou ativos

### 3. Order (Pedido) - **CHAVE COMPOSTA**

```cql
CREATE TABLE orders (
    customer_id uuid,
    order_date timestamp,
    order_id uuid,
    status text,
    total_amount decimal,
    shipping_address text,
    payment_method text,
    notes text,
    PRIMARY KEY (customer_id, order_date, order_id)
) WITH CLUSTERING ORDER BY (order_date DESC);

CREATE INDEX ON orders (status);
```

**Conceito:** Modelagem orientada à query "buscar pedidos de um cliente".

#### Anatomia da Chave Composta

```
PRIMARY KEY (customer_id, order_date, order_id)
             └────┬────┘  └──────┬──────────┘
           Partition Key   Clustering Keys
```

**Partition Key (`customer_id`):**
- Determina em qual nó do cluster os dados ficam
- Todos os pedidos de um cliente ficam **juntos na mesma partição**
- Query eficiente: `WHERE customer_id = ?`
- Query ineficiente: Buscar sem `customer_id` (full cluster scan)

**Clustering Keys (`order_date`, `order_id`):**
- Determinam a **ordenação dentro da partição**
- `order_date DESC` - Pedidos mais recentes aparecem primeiro
- `order_id` - Garante unicidade quando há pedidos no mesmo timestamp
- Permite queries por período: `WHERE customer_id = ? AND order_date >= ? AND order_date <= ?`

#### Exemplo de Dados na Partição

```
Partition: customer_id = 123e4567-e89b-12d3-a456-426614174000
│
├─ 2025-01-15 14:30:00 | order_id: aaa-111 | status: DELIVERED | total: 1500.00
├─ 2025-01-14 10:20:00 | order_id: bbb-222 | status: SHIPPED   | total: 890.50
├─ 2025-01-10 08:15:00 | order_id: ccc-333 | status: PENDING   | total: 2300.00
└─ 2025-01-05 16:45:00 | order_id: ddd-444 | status: DELIVERED | total: 450.00
```

#### Queries Eficientes vs Ineficientes

**EFICIENTES:**
```cql
-- Buscar todos pedidos de um cliente (usa partition key)
SELECT * FROM orders WHERE customer_id = ?;

-- Buscar pedidos recentes de um cliente (usa clustering key)
SELECT * FROM orders WHERE customer_id = ? AND order_date >= '2025-01-01';

-- Buscar pedidos em período específico
SELECT * FROM orders WHERE customer_id = ?
  AND order_date >= '2025-01-01' AND order_date <= '2025-01-31';
```

**INEFICIENTES:**
```cql
-- Buscar todos pedidos com status PENDING (full cluster scan + ALLOW FILTERING)
SELECT * FROM orders WHERE status = 'PENDING' ALLOW FILTERING;

-- Buscar pedido por order_id sem customer_id (busca em todas partições)
SELECT * FROM orders WHERE order_id = ? ALLOW FILTERING;

-- Buscar por data sem customer_id (não pode usar clustering key)
SELECT * FROM orders WHERE order_date >= '2025-01-01' ALLOW FILTERING;
```

### 4. OrderItem (Item do Pedido)

```cql
CREATE TABLE order_items (
    order_id uuid,
    product_id uuid,
    product_name text,
    unit_price decimal,
    quantity int,
    subtotal decimal,
    PRIMARY KEY (order_id, product_id)
);
```

**Conceito:** Todos os itens de um pedido ficam na mesma partição.

- **Partition Key:** `order_id` - Todos os itens do pedido juntos
- **Clustering Key:** `product_id` - Garante unicidade do produto no pedido
- **Denormalização:** `product_name` e `unit_price` são duplicados (sem JOIN)
- **Uso:** Buscar todos itens de um pedido é uma leitura rápida (single partition)

## Conceitos Cassandra Demonstrados

### 1. Partition Key - Distribuição dos Dados

A partition key determina **em qual nó do cluster** os dados são armazenados.

```
Cluster com 3 nós:
│
├─ Nó 1: Clientes com hash(id) % 3 = 0
│         Pedidos com hash(customer_id) % 3 = 0
│
├─ Nó 2: Clientes com hash(id) % 3 = 1
│         Pedidos com hash(customer_id) % 3 = 1
│
└─ Nó 3: Clientes com hash(id) % 3 = 2
          Pedidos com hash(customer_id) % 3 = 2
```

**Vantagens:**
- Leitura/escrita distribuída
- Escalabilidade linear (adicione mais nós)
- Sem ponto único de falha

**Cuidados:**
- Evite partition keys com poucos valores distintos (ex: `status`)
- Evite hot partitions (clientes com milhares de pedidos)

### 2. Clustering Keys - Ordenação e Unicidade

Clustering keys determinam a **ordenação física dos dados** dentro da partição.

```cql
PRIMARY KEY (customer_id, order_date, order_id)
WITH CLUSTERING ORDER BY (order_date DESC);
```

Os dados ficam fisicamente ordenados no disco:

```
customer_id=123: [2025-01-15] [2025-01-14] [2025-01-10] [2025-01-05]
                      ↓            ↓            ↓            ↓
                  Mais recente                          Mais antigo
```

**Vantagens:**
- Ordenação gratuita (não precisa ORDER BY)
- Range queries eficientes (`>=`, `<=`)
- Dados relacionados juntos (melhor cache)

### 3. Denormalização - Sem JOINs

No Cassandra, **duplicamos dados intencionalmente** para evitar JOINs.

**MySQL (Normalizado):**
```sql
-- 3 tabelas, 2 JOINs
SELECT o.*, c.name, c.email
FROM orders o
JOIN customers c ON o.customer_id = c.id
JOIN order_items oi ON oi.order_id = o.id
WHERE c.id = ?;
```

**Cassandra (Denormalizado):**
```cql
-- 2 queries simples, sem JOINs
SELECT * FROM orders WHERE customer_id = ?;
SELECT * FROM order_items WHERE order_id = ?;
```

**Trade-off:**
- Leitura muito mais rápida (sem JOINs)
- Queries simples e previsíveis
- Dados duplicados ocupam mais espaço
- Atualização requer múltiplas escritas

### 4. Índices Secundários - Uso Moderado

Índices secundários no Cassandra são **menos eficientes** que no MySQL.

```cql
CREATE INDEX ON orders (status);
```

**Como funciona:**
- Cassandra cria uma tabela oculta indexando `status -> partition keys`
- Query por índice secundário consulta **todos os nós** do cluster
- Performance degrada com o crescimento do cluster

**Quando usar:**
- Campos com baixa cardinalidade (poucos valores distintos)
- Queries infrequentes
- Tabelas pequenas

**Alternativa melhor:**
Crie uma tabela denormalizada:

```cql
CREATE TABLE orders_by_status (
    status text,
    order_date timestamp,
    order_id uuid,
    customer_id uuid,
    total_amount decimal,
    PRIMARY KEY (status, order_date, order_id)
) WITH CLUSTERING ORDER BY (order_date DESC);
```

Agora buscar por status é eficiente!

## Configuração do Cassandra

### application.yml

```yaml
spring:
  application:
    name: ordersystem-cassandra

  cassandra:
    keyspace-name: ordersystem
    contact-points: localhost
    port: 9042
    local-datacenter: datacenter1
    schema-action: create_if_not_exists
    request:
      timeout: 10s
      consistency: LOCAL_ONE
    connection:
      connect-timeout: 5s
      init-query-timeout: 10s

  data:
    cassandra:
      repositories:
        enabled: true

server:
  port: 8080
```

### podman-compose.yml

```yaml
services:
  cassandra:
    image: cassandra:5.0
    container_name: cassandra-ordersystem
    ports:
      - "9042:9042"  # CQL native transport
      - "7000:7000"  # Inter-node communication
      - "7199:7199"  # JMX monitoring
    environment:
      - CASSANDRA_CLUSTER_NAME=OrderSystemCluster
      - CASSANDRA_DC=datacenter1
      - CASSANDRA_RACK=rack1
      - MAX_HEAP_SIZE=512M
      - HEAP_NEWSIZE=128M
    volumes:
      - cassandra_data:/var/lib/cassandra
      - ./init-scripts:/docker-entrypoint-initdb.d:z
    healthcheck:
      test: ["CMD-SHELL", "cqlsh -e 'describe cluster'"]
      interval: 30s
      timeout: 10s
      retries: 5
      start_period: 60s
```

## Como Executar

### 1. Subir Cassandra via Podman Compose

```bash
podman-compose up -d
```

Isso irá criar:
- Container Cassandra 5.0 na porta 9042
- Cluster com nome `OrderSystemCluster`
- Volumes persistentes para dados
- Healthcheck automático

### 2. Verificar saúde do container

```bash
# Verificar status
podman-compose ps

# Logs do Cassandra
podman-compose logs cassandra

# Testar conectividade
podman exec -it cassandra-ordersystem cqlsh -e "DESCRIBE CLUSTER"
```

### 3. Criar o Schema

```bash
podman exec -it cassandra-ordersystem cqlsh -f /docker-entrypoint-initdb.d/01-schema.cql
```

### 4. (Opcional) Inserir Dados de Exemplo

```bash
podman exec -it cassandra-ordersystem cqlsh -f /docker-entrypoint-initdb.d/02-sample-data.cql
```

### 5. Executar a aplicação

```bash
mvn spring-boot:run
```

A aplicação estará disponível em `http://localhost:8080`

### 6. Verificar dados no Cassandra

```bash
# Entrar no CQL shell
podman exec -it cassandra-ordersystem cqlsh

# Usar o keyspace
USE ordersystem;

# Listar tabelas
DESCRIBE TABLES;

# Contar registros
SELECT COUNT(*) FROM customers;
SELECT COUNT(*) FROM products;
SELECT COUNT(*) FROM orders;

# Visualizar dados
SELECT * FROM customers LIMIT 10;
SELECT * FROM products LIMIT 10;
SELECT * FROM orders LIMIT 10;

# Buscar pedidos de um cliente específico
SELECT * FROM orders WHERE customer_id = <uuid>;

# Buscar itens de um pedido
SELECT * FROM order_items WHERE order_id = <uuid>;
```

## API REST

### Endpoints Disponíveis

#### Customers (Clientes)

| Método | Endpoint | Descrição | Exemplo |
|--------|----------|-----------|---------|
| GET | `/api/customers` | Lista todos os clientes | - |
| GET | `/api/customers/{id}` | Busca por ID | `507f1f77-bcf8-6cd7-9943-9011` |
| GET | `/api/customers/email/{email}` | Busca por email | `joao@email.com` |
| GET | `/api/customers/city/{city}` | Lista por cidade | `São Paulo` |
| GET | `/api/customers/state/{state}` | Lista por estado | `SP` |
| POST | `/api/customers` | Cria novo cliente | Ver exemplo abaixo |
| PUT | `/api/customers/{id}` | Atualiza cliente | Ver exemplo abaixo |
| DELETE | `/api/customers/{id}` | Deleta cliente | - |

#### Products (Produtos)

| Método | Endpoint | Descrição | Exemplo |
|--------|----------|-----------|---------|
| GET | `/api/products` | Lista todos os produtos | - |
| GET | `/api/products/{id}` | Busca por ID | `507f1f77-bcf8-6cd7-9943-9012` |
| GET | `/api/products/active` | Lista produtos ativos | - |
| GET | `/api/products/category/{category}` | Lista por categoria | `Eletrônicos` |
| POST | `/api/products` | Cria novo produto | Ver exemplo abaixo |
| PUT | `/api/products/{id}` | Atualiza produto | Ver exemplo abaixo |
| PATCH | `/api/products/{id}/deactivate` | Desativa produto | - |
| DELETE | `/api/products/{id}` | Deleta produto | - |

#### Orders (Pedidos)

| Método | Endpoint | Descrição | Exemplo |
|--------|----------|-----------|---------|
| GET | `/api/orders/customer/{customerId}` | Pedidos por cliente | - |
| GET | `/api/orders/customer/{customerId}/status/{status}` | Filtrar por status | `PENDING` |
| GET | `/api/orders/customer/{customerId}/date-range?startDate=X&endDate=Y` | Por período | `2025-01-01T00:00:00` |
| GET | `/api/orders/status/{status}` | Todos pedidos por status | `SHIPPED` |
| GET | `/api/orders/{orderId}/items` | Itens de um pedido | - |
| POST | `/api/orders` | Cria novo pedido | Ver exemplo abaixo |
| PATCH | `/api/orders/{customerId}/{orderId}/status?status={status}` | Atualiza status | `DELIVERED` |
| DELETE | `/api/orders/{customerId}/{orderId}` | Deleta pedido | - |

### Exemplos de Requisições

#### 1. Criar Cliente

```bash
curl -X POST http://localhost:8080/api/customers \
  -H "Content-Type: application/json" \
  -d '{
    "name": "João Silva",
    "email": "joao@email.com",
    "phone": "11-98765-4321",
    "address": "Rua das Flores, 123",
    "city": "São Paulo",
    "state": "SP",
    "zipCode": "01234-567"
  }'
```

#### 2. Criar Produto

```bash
curl -X POST http://localhost:8080/api/products \
  -H "Content-Type: application/json" \
  -d '{
    "name": "MacBook Pro M3",
    "description": "MacBook Pro com chip M3",
    "price": 12999.00,
    "stock": 5,
    "category": "Eletrônicos"
  }'
```

#### 3. Criar Pedido

```bash
curl -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "123e4567-e89b-12d3-a456-426614174000",
    "shippingAddress": "Rua das Flores, 123",
    "paymentMethod": "Cartão de Crédito",
    "notes": "Entregar no período da tarde",
    "items": [
      {
        "productId": "507f1f77-bcf8-6cd7-9943-9011",
        "productName": "MacBook Pro M3",
        "unitPrice": 12999.00,
        "quantity": 1
      },
      {
        "productId": "507f1f77-bcf8-6cd7-9943-9012",
        "productName": "Mouse Logitech",
        "unitPrice": 450.00,
        "quantity": 2
      }
    ]
  }'
```

#### 4. Buscar pedidos de um cliente

```bash
curl http://localhost:8080/api/orders/customer/123e4567-e89b-12d3-a456-426614174000
```

#### 5. Buscar pedidos por status

```bash
curl http://localhost:8080/api/orders/customer/123e4567-e89b-12d3-a456-426614174000/status/PENDING
```

#### 6. Buscar pedidos por período

```bash
curl "http://localhost:8080/api/orders/customer/123e4567-e89b-12d3-a456-426614174000/date-range?startDate=2025-01-01T00:00:00&endDate=2025-01-31T23:59:59"
```

#### 7. Atualizar status do pedido

```bash
curl -X PATCH "http://localhost:8080/api/orders/123e4567-e89b-12d3-a456-426614174000/507f1f77-bcf8-6cd7-9943-9011/status?status=SHIPPED"
```

## Status de Pedidos

- `PENDING` - Aguardando processamento
- `PROCESSING` - Em processamento
- `SHIPPED` - Enviado
- `DELIVERED` - Entregue
- `CANCELLED` - Cancelado

## Queries CQL Avançadas

### 1. Buscar pedidos de um cliente

```cql
-- Query eficiente (usa partition key)
SELECT * FROM orders WHERE customer_id = 123e4567-e89b-12d3-a456-426614174000;
```

### 2. Buscar pedidos recentes

```cql
-- Query eficiente (usa partition key + clustering key)
SELECT * FROM orders
WHERE customer_id = 123e4567-e89b-12d3-a456-426614174000
  AND order_date >= '2025-01-01';
```

### 3. Buscar pedidos em período específico

```cql
-- Range query eficiente
SELECT * FROM orders
WHERE customer_id = 123e4567-e89b-12d3-a456-426614174000
  AND order_date >= '2025-01-01'
  AND order_date <= '2025-01-31';
```

### 4. Buscar pedidos por status (com índice)

```cql
-- Usa índice secundário (menos eficiente)
SELECT * FROM orders WHERE status = 'PENDING' ALLOW FILTERING;
```

### 5. Buscar itens de um pedido

```cql
-- Query eficiente (usa partition key)
SELECT * FROM order_items WHERE order_id = 507f1f77-bcf8-6cd7-9943-9011;
```

### 6. Agregar total por cliente

```cql
-- Agregação simples
SELECT customer_id, SUM(total_amount)
FROM orders
WHERE customer_id = 123e4567-e89b-12d3-a456-426614174000;
```

## Cassandra vs MySQL - Comparação

| Aspecto | Cassandra | MySQL |
|---------|-----------|-------|
| **Tipo** | NoSQL Orientado a Colunas | SQL Relacional |
| **Arquitetura** | Distribuída (P2P) | Centralizada (Master-Slave) |
| **CAP Theorem** | AP (Availability + Partition Tolerance) | CA (Consistency + Availability) |
| **Modelagem** | Query-first (denormalizada) | Entity-first (normalizada) |
| **Chave Primária** | Partition Key + Clustering Keys | ID único auto-incremento |
| **Relacionamentos** | Sem JOINs (duplicação) | Foreign Keys + JOINs |
| **Queries** | Restritas (sempre partition key) | Flexíveis (qualquer WHERE) |
| **Ordenação** | Física (clustering keys) | Lógica (ORDER BY) |
| **Índices** | Secundários limitados | Múltiplos índices eficientes |
| **Escalabilidade** | Horizontal (linear) | Vertical (mais recursos) |
| **Write Performance** | Muito rápida (append-only) | Moderada (B-tree updates) |
| **Read Performance** | Rápida (single partition) | Rápida (com índices) |
| **Transações** | Lightweight transactions | ACID completo |
| **Consistência** | Tunável (eventual/strong) | Strong consistency |
| **Alta Disponibilidade** | Sem ponto único de falha | Requer replicação configurada |
| **Uso Ideal** | Grandes volumes, time-series | Transações complexas, reports |

## Casos de Uso Ideais

### Quando usar Cassandra

**Grandes volumes de escritas**
- IoT sensors gerando milhões de eventos/segundo
- Logs de aplicações em larga escala
- Métricas e telemetria

**Time-series data**
- Histórico de pedidos, transações, eventos
- Monitoramento e observabilidade
- Séries temporais financeiras

**Alta disponibilidade crítica**
- Aplicações 24/7 sem downtime
- Sistemas globalmente distribuídos
- Tolerância a falhas de data centers

**Escalabilidade linear**
- Crescimento previsível e constante
- Necessidade de adicionar capacidade rapidamente
- Cargas de trabalho distribuídas

**Dados denormalizados**
- Catálogos de produtos
- Perfis de usuários
- Feeds de atividades

### Quando NÃO usar Cassandra

**Transações ACID complexas**
Use PostgreSQL ou MySQL para:
- Sistemas financeiros com múltiplas operações atômicas
- E-commerce com inventário crítico
- Qualquer sistema que requer strong consistency

**Queries ad-hoc e analytics**
Cassandra não é bom para:
- Relatórios complexos com múltiplos filtros
- Queries exploratórias (sem partition key definida)
- Data warehousing e BI

**Relacionamentos complexos**
Use SQL quando:
- Múltiplos JOINs entre tabelas
- Normalização é crítica
- Schema estável e bem definido

**Pequenos volumes de dados**
Cassandra tem overhead para:
- Aplicações com poucos dados (< 100GB)
- Baixo throughput (< 1000 writes/sec)
- Deploy de um único nó

## Arquitetura do Sistema

```
┌─────────────┐      ┌─────────────┐      ┌─────────────────┐
│   Client    │─────▶│   Spring    │─────▶│    Cassandra    │
│  (Browser)  │      │    Boot     │      │     Cluster     │
└─────────────┘      └─────────────┘      └─────────────────┘
                            │                       │
                            ▼                       ▼
                  ┌──────────────────┐    ┌─────────────────┐
                  │  Spring Data     │    │  Partitioning   │
                  │  Cassandra       │    │  - Partition Key│
                  │  - Repositories  │    │  - Clustering   │
                  │  - CQL Queries   │    │  - Replication  │
                  └──────────────────┘    └─────────────────┘
```

## Comandos Úteis Cassandra

### Conectar ao CQL Shell

```bash
# Via Podman
podman exec -it cassandra-ordersystem cqlsh

# Local
cqlsh localhost 9042
```

### Queries Básicas

```cql
-- Usar keyspace
USE ordersystem;

-- Listar tabelas
DESCRIBE TABLES;

-- Descrever estrutura de uma tabela
DESCRIBE TABLE orders;

-- Contar documentos
SELECT COUNT(*) FROM customers;
SELECT COUNT(*) FROM products;
SELECT COUNT(*) FROM orders;

-- Listar todos registros (use LIMIT!)
SELECT * FROM customers LIMIT 10;
SELECT * FROM products LIMIT 10;
SELECT * FROM orders LIMIT 10;

-- Buscar por partition key
SELECT * FROM orders WHERE customer_id = 123e4567-e89b-12d3-a456-426614174000;

-- Buscar com range query (clustering key)
SELECT * FROM orders
WHERE customer_id = 123e4567-e89b-12d3-a456-426614174000
  AND order_date >= '2025-01-01';

-- Buscar por índice secundário
SELECT * FROM products WHERE category = 'Eletrônicos';

-- Agregar dados
SELECT customer_id, COUNT(*) as total_orders, SUM(total_amount) as total_spent
FROM orders
WHERE customer_id = 123e4567-e89b-12d3-a456-426614174000;

-- Ordenação (já vem ordenado por clustering key!)
SELECT * FROM orders WHERE customer_id = ? LIMIT 5;  -- 5 pedidos mais recentes
```

### Operações de Manutenção

```cql
-- Criar índice
CREATE INDEX orders_status_idx ON orders (status);

-- Listar índices
DESCRIBE INDEX orders_status_idx;

-- Remover índice
DROP INDEX orders_status_idx;

-- Estatísticas da tabela
SELECT * FROM system.size_estimates WHERE table_name = 'orders';

-- Truncar tabela (CUIDADO!)
TRUNCATE orders;

-- Deletar dados antigos
DELETE FROM orders WHERE customer_id = ? AND order_date < '2024-01-01';
```

### Comandos de Cluster

```bash
# Status do cluster
podman exec cassandra-ordersystem nodetool status

# Estatísticas de performance
podman exec cassandra-ordersystem nodetool tablestats ordersystem

# Ver compactions
podman exec cassandra-ordersystem nodetool compactionstats

# Flush memtables para disco
podman exec cassandra-ordersystem nodetool flush

# Repair de dados
podman exec cassandra-ordersystem nodetool repair ordersystem

# Informações de rings
podman exec cassandra-ordersystem nodetool ring
```

## Boas Práticas

### Recomendações

**Sempre usar partition key nas queries**
- Query sem partition key = full cluster scan (MUITO lento)
- Modele suas tabelas baseado nas queries mais frequentes

**Evite partition keys com baixa cardinalidade**
- Ruim: `status` como partition key (apenas 5 valores)
- Bom: `customer_id` como partition key (milhares de valores)

**Evite hot partitions**
- Não coloque milhares de registros em uma única partição
- Considere bucketing por tempo (ex: `customer_id + month`)

**Use clustering keys para ordenação**
- Ordenação física é gratuita e muito rápida
- Evite ORDER BY em queries (já vem ordenado!)

**Denormalize dados intencionalmente**
- Duplique dados para evitar JOINs
- Armazene dados calculados (ex: `total_amount`)

**Use batch statements com moderação**
- Bom para: Escrever dados na mesma partição
- Ruim para: Escrever em partições diferentes

**Configure replication factor adequado**
- Desenvolvimento: RF=1
- Produção: RF=3 (mínimo)

**Monitore tamanho das partições**
- Partições > 100MB podem degradar performance
- Use `nodetool tablestats` para monitorar

### O que evitar

**ALLOW FILTERING em produção**
- Força full table scan
- Performance degrada com crescimento de dados
- Crie índices ou tabelas denormalizadas

**Índices secundários em excesso**
- Cada índice = uma tabela oculta
- Queries consultam todos os nós
- Use apenas para queries infrequentes

**UPDATE sem WHERE**
- Não existe UPDATE sem WHERE no Cassandra
- Sempre especifique partition key completa

**SELECT * sem LIMIT**
- Pode retornar milhões de registros
- Sempre use LIMIT em queries exploratórias

**Partition keys muito granulares**
- Ruim: UUID aleatório (cada registro = 1 partição)
- Bom: Agrupamento lógico (ex: customer_id)

## Troubleshooting

### Cassandra não conecta

```bash
# 1. Verificar se container está rodando
podman-compose ps

# 2. Verificar logs
podman logs cassandra-ordersystem

# 3. Testar conectividade CQL
podman exec -it cassandra-ordersystem cqlsh -e "DESCRIBE CLUSTER"

# 4. Verificar porta 9042
netstat -an | grep 9042
# Ou no Windows:
netstat -an | findstr 9042
```

### Aplicação não inicia

```bash
# 1. Verificar se Cassandra está acessível
podman exec cassandra-ordersystem nodetool status

# 2. Verificar configurações em application.yml
# - keyspace-name: ordersystem
# - contact-points: localhost
# - port: 9042
# - local-datacenter: datacenter1

# 3. Verificar se schema foi criado
podman exec -it cassandra-ordersystem cqlsh -e "DESCRIBE KEYSPACE ordersystem"

# 4. Ver logs da aplicação
mvn spring-boot:run
```

### Query muito lenta

```cql
-- 1. Verificar se está usando partition key
-- Lento (sem partition key):
SELECT * FROM orders WHERE status = 'PENDING' ALLOW FILTERING;

-- Rápido (com partition key):
SELECT * FROM orders WHERE customer_id = ?;

-- 2. Verificar índices
DESCRIBE INDEX orders_status_idx;

-- 3. Analisar tracing
TRACING ON;
SELECT * FROM orders WHERE customer_id = ?;
TRACING OFF;

-- 4. Ver estatísticas da tabela
SELECT * FROM system.size_estimates WHERE table_name = 'orders';
```

### Partições muito grandes

```bash
# 1. Identificar partições grandes
podman exec cassandra-ordersystem nodetool tablestats ordersystem.orders

# 2. Ver tamanho por partição
podman exec -it cassandra-ordersystem cqlsh
SELECT customer_id, COUNT(*) as count
FROM orders
GROUP BY customer_id
ALLOW FILTERING;

# 3. Solução: Implementar bucketing
# Crie nova tabela com partition key composta:
# PRIMARY KEY ((customer_id, bucket), order_date, order_id)
# Onde bucket = year_month (ex: "2025-01")
```

## Recursos Adicionais

- [Cassandra Documentation](https://cassandra.apache.org/doc/latest/)
- [Spring Data Cassandra Reference](https://docs.spring.io/spring-data/cassandra/docs/current/reference/html/)
- [DataStax Academy - Free Courses](https://www.datastax.com/learn)
- [Cassandra Query Language (CQL)](https://cassandra.apache.org/doc/latest/cassandra/cql/)
- [Modeling Data in Cassandra](https://cassandra.apache.org/doc/latest/cassandra/data_modeling/)

## Autor

**Projeto desenvolvido para fins educacionais - Pós-graduação Java - UniPDS**

**Rodrigo Fernandes - RAMBO**

## Licença

Este projeto é livre para uso educacional.
