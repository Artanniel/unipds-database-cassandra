package br.com.unipds.ordersystemcassandra.repository;

import br.com.unipds.ordersystemcassandra.model.Order;
import org.springframework.data.cassandra.repository.CassandraRepository;
import org.springframework.data.cassandra.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Repositório Spring Data Cassandra para a entidade Order.
 *
 * Demonstra queries eficientes e ineficientes em Cassandra, destacando
 * a importância da modelagem orientada a queries.
 *
 * CONCEITOS CASSANDRA DEMONSTRADOS:
 * - Queries eficientes com partition key: findByCustomerId
 * - Range queries em clustering keys: findByCustomerIdAndOrderDateBetween
 * - Filtros secundários com ALLOW FILTERING: findByCustomerIdAndStatus
 * - Full table scans: findByStatus (muito lento!)
 *
 * MODELAGEM DA TABELA ORDERS:
 * - Partition key: customer_id (agrupa pedidos por cliente)
 * - Clustering keys: order_date, order_id (ordenação cronológica + unicidade)
 * - Permite queries eficientes: "pedidos do cliente X" e "pedidos do cliente X em período Y"
 *
 * PERFORMANCE DAS QUERIES:
 * - findByCustomerId: O(1) + O(pedidos do cliente) - MUITO RÁPIDO
 * - findByCustomerIdAndOrderDateBetween: O(1) + O(pedidos no período) - RÁPIDO
 * - findByCustomerIdAndStatus: O(1) + O(pedidos do cliente) + filtro - MÉDIO
 * - findByStatus: O(n) onde n = todos os pedidos - MUITO LENTO
 *
 * DIFERENÇAS DO JPA/SQL:
 * - Sem join: Não pode fazer JOIN com customers ou order_items
 * - Ordenação fixa: Pedidos sempre ordenados por order_date (clustering key)
 * - Chave composta: Precisa customer_id + order_date + order_id para update/delete
 * - Sem pagination com OFFSET: Use token-based pagination
 *
 * IMPORTANTE - QUERIES INEFICIENTES:
 * findByStatus() faz full table scan, lendo TODOS os pedidos de TODOS os clientes.
 * Use apenas para relatórios administrativos ou com datasets pequenos.
 *
 * MODELAGEM ALTERNATIVA PARA QUERIES POR STATUS:
 * Criar tabela denormalizada 'orders_by_status':
 * - Partition key: (status)
 * - Clustering keys: (order_date, customer_id, order_id)
 * - Permite: SELECT * FROM orders_by_status WHERE status = 'PENDING'
 * - Performance: O(1) + O(pedidos com esse status)
 *
 * @see br.com.unipds.ordersystemcassandra.model.Order
 * @see br.com.unipds.ordersystemcassandra.service.OrderService
 */
@Repository
public interface OrderRepository extends CassandraRepository<Order, UUID> {

    /**
     * Busca todos os pedidos de um cliente.
     *
     * CASSANDRA: Query MUITO EFICIENTE - usa partition key diretamente.
     *
     * CQL: SELECT * FROM orders WHERE customer_id = ?
     *
     * PERFORMANCE: O(1) para localizar a partição + O(n) para ler n pedidos.
     * Todos os pedidos do cliente estão na mesma partição (mesmo nó).
     * Pedidos já vêm ordenados por order_date (clustering key).
     *
     * IMPORTANTE: Esta é a query mais eficiente possível em Cassandra!
     * A modelagem da tabela foi projetada especificamente para este caso de uso.
     *
     * @param customerId ID do cliente
     * @return Lista de pedidos do cliente, ordenados por data (mais recentes primeiro se clustering DESC)
     */
    List<Order> findByCustomerId(UUID customerId);

    /**
     * Busca pedidos de um cliente filtrados por status.
     *
     * CASSANDRA: Query eficiente na partition, com filtro adicional.
     *
     * CQL: SELECT * FROM orders WHERE customer_id = ? AND status = ? ALLOW FILTERING
     *
     * PERFORMANCE: O(1) para localizar partição + O(n) para ler pedidos + filtro por status.
     * Mais lento que findByCustomerId porque precisa filtrar os resultados.
     *
     * ALLOW FILTERING: Necessário porque 'status' não faz parte da chave primária.
     * Cassandra lê todos os pedidos do cliente e filtra por status em memória.
     *
     * ALTERNATIVA EFICIENTE: Criar tabela 'orders_by_customer_and_status'
     * com partition key (customer_id, status).
     *
     * @param customerId ID do cliente
     * @param status     Status do pedido (PENDING, PROCESSING, SHIPPED, etc)
     * @return Lista de pedidos do cliente com o status especificado
     */
    @Query("SELECT * FROM orders WHERE customer_id = ?0 AND status = ?1 ALLOW FILTERING")
    List<Order> findByCustomerIdAndStatus(UUID customerId, String status);

    /**
     * Busca pedidos de um cliente em um período de datas.
     *
     * CASSANDRA: Query MUITO EFICIENTE - usa partition key + range em clustering key.
     *
     * CQL: SELECT * FROM orders WHERE customer_id = ? AND order_date >= ? AND order_date <= ?
     *
     * PERFORMANCE: O(1) para localizar partição + O(pedidos no período).
     * NÃO precisa ALLOW FILTERING porque order_date é clustering key!
     *
     * IMPORTANTE: Este é um exemplo perfeito de modelagem Cassandra correta.
     * - customer_id (partition key): localiza a partição rapidamente
     * - order_date (clustering key): permite range queries eficientes
     * - Resultado já vem ordenado por data
     *
     * EXEMPLO DE USO:
     * Buscar pedidos do cliente X entre 01/01/2024 e 31/01/2024
     *
     * @param customerId ID do cliente
     * @param startDate  Data inicial do período (inclusiva)
     * @param endDate    Data final do período (inclusiva)
     * @return Lista de pedidos do cliente no período, ordenados por data
     */
    @Query("SELECT * FROM orders WHERE customer_id = ?0 AND order_date >= ?1 AND order_date <= ?2")
    List<Order> findByCustomerIdAndOrderDateBetween(UUID customerId, LocalDateTime startDate, LocalDateTime endDate);

    /**
     * Busca todos os pedidos por status (QUALQUER cliente).
     *
     * CASSANDRA: Query MUITO INEFICIENTE - full table scan!
     *
     * CQL: SELECT * FROM orders WHERE status = ? ALLOW FILTERING
     *
     * PERFORMANCE: O(n) onde n = TODOS os pedidos de TODOS os clientes.
     * Cassandra precisa ler TODAS as partições (todos os nós do cluster).
     *
     * ALLOW FILTERING: Obrigatório porque não usa partition key.
     * Esta query viola o princípio fundamental do Cassandra.
     *
     * QUANDO USAR: Apenas para relatórios administrativos ocasionais ou datasets pequenos.
     * NUNCA use em produção para tabelas grandes ou queries frequentes!
     *
     * MODELAGEM CORRETA:
     * Criar tabela denormalizada 'orders_by_status':
     * - Partition key: status
     * - Clustering keys: order_date, customer_id, order_id
     * - Duplicar dados: cada pedido existe em 'orders' e 'orders_by_status'
     * - Custo: Espaço em disco dobrado, mas queries ficam O(1)
     *
     * Exemplo CQL para tabela otimizada:
     * CREATE TABLE orders_by_status (
     *     status text,
     *     order_date timestamp,
     *     customer_id uuid,
     *     order_id uuid,
     *     ...outros campos...
     *     PRIMARY KEY (status, order_date, customer_id, order_id)
     * )
     *
     * @param status Status do pedido
     * @return Lista de TODOS os pedidos com esse status (lento!)
     */
    @Query("SELECT * FROM orders WHERE status = ?0 ALLOW FILTERING")
    List<Order> findByStatus(String status);
}
