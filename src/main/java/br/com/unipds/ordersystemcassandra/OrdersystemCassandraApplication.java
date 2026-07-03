package br.com.unipds.ordersystemcassandra;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Classe principal da aplicação Order System com Apache Cassandra.
 *
 * Sistema de gerenciamento de pedidos demonstrando conceitos do Apache Cassandra
 * integrado com Spring Boot e Spring Data Cassandra.
 *
 * ARQUITETURA DA APLICAÇÃO:
 * - Modelos: Customer, Product, Order, OrderItem (entidades Cassandra)
 * - DTOs: CreateOrderRequest, OrderItemRequest (objetos de transferência)
 * - Repositories: Interfaces Spring Data Cassandra para acesso aos dados
 * - Services: Camada de lógica de negócio
 * - Controllers: API REST com endpoints HTTP
 *
 * CONCEITOS CASSANDRA DEMONSTRADOS:
 * - Partition Keys: Distribuição de dados no cluster (customer_id, order_id, product_id)
 * - Clustering Keys: Ordenação dentro de partições (order_date em orders)
 * - Chaves Compostas: Múltiplos campos formando a chave primária
 * - Denormalização: Duplicação de dados para evitar joins (productName, unitPrice)
 * - ALLOW FILTERING: Queries sem partition key (lentas, evitar em produção)
 * - UUID: Identificadores únicos gerados na aplicação
 * - Sem Joins: Queries separadas para buscar dados relacionados
 * - Sem Transações: Operações multi-tabela sem garantia de atomicidade
 *
 * MODELAGEM DAS TABELAS:
 * 1. customers: partition key (id)
 * 2. products: partition key (id)
 * 3. orders: partition key (customer_id), clustering keys (order_date, order_id)
 * 4. order_items: partition key (order_id), clustering key (product_id)
 *
 * QUERIES EFICIENTES (usam partition key):
 * - Buscar cliente por ID
 * - Buscar produto por ID
 * - Buscar pedidos de um cliente
 * - Buscar pedidos de um cliente em um período
 * - Buscar itens de um pedido
 *
 * QUERIES INEFICIENTES (ALLOW FILTERING - evitar):
 * - Buscar cliente por email/cidade/estado
 * - Buscar produtos por categoria
 * - Buscar todos os pedidos por status
 *
 * DIFERENÇAS DO JPA/SQL:
 * - Sem @OneToMany/@ManyToOne: Relacionamentos são apenas UUIDs
 * - Sem @Transactional: Não há rollback automático entre tabelas
 * - Sem cascade: Delete manual de entidades relacionadas
 * - Sem joins: Queries separadas para buscar dados relacionados
 * - UUID em vez de auto-increment: Geração de IDs na aplicação
 * - Upsert: save() funciona como insert ou update
 *
 * CONFIGURAÇÃO:
 * Configure o Cassandra em application.properties:
 * - spring.cassandra.contact-points: localhost ou IPs dos nós
 * - spring.cassandra.port: 9042 (padrão)
 * - spring.cassandra.keyspace-name: ordersystem
 * - spring.cassandra.local-datacenter: datacenter1
 *
 * SCHEMA CASSANDRA:
 * Execute os scripts CQL para criar keyspace e tabelas antes de iniciar:
 * - CREATE KEYSPACE ordersystem WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1};
 * - CREATE TABLE customers (id uuid PRIMARY KEY, name text, email text, ...);
 * - CREATE TABLE products (id uuid PRIMARY KEY, name text, price decimal, ...);
 * - CREATE TABLE orders (customer_id uuid, order_date timestamp, order_id uuid, ..., PRIMARY KEY (customer_id, order_date, order_id));
 * - CREATE TABLE order_items (order_id uuid, product_id uuid, ..., PRIMARY KEY (order_id, product_id));
 *
 * ENDPOINTS DA API:
 * - /api/customers - CRUD de clientes
 * - /api/products - CRUD de produtos
 * - /api/orders - CRUD de pedidos com itens
 *
 * PARA EXECUTAR:
 * 1. Instale e inicie o Apache Cassandra
 * 2. Execute os scripts de criação de schema
 * 3. Configure application.properties
 * 4. Execute: mvn spring-boot:run
 * 5. Acesse: http://localhost:8080/api/customers
 *
 * @author Sistema de Pedidos Cassandra
 * @version 1.0
 * @see org.springframework.boot.autoconfigure.SpringBootApplication
 */
@SpringBootApplication
public class OrdersystemCassandraApplication {

    /**
     * Método principal que inicia a aplicação Spring Boot.
     *
     * Spring Boot configura automaticamente:
     * - Servidor web Tomcat embarcado
     * - Conexão com Cassandra via Spring Data
     * - Controllers REST
     * - Serialização JSON
     * - Logging
     *
     * @param args Argumentos da linha de comando (não utilizados)
     */
    public static void main(String[] args) {
        SpringApplication.run(OrdersystemCassandraApplication.class, args);
    }

}
