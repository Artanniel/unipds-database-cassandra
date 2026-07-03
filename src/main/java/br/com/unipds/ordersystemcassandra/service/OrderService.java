package br.com.unipds.ordersystemcassandra.service;

import br.com.unipds.ordersystemcassandra.model.Order;
import br.com.unipds.ordersystemcassandra.model.OrderItem;
import br.com.unipds.ordersystemcassandra.repository.OrderItemRepository;
import br.com.unipds.ordersystemcassandra.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Serviço de negócios para gerenciamento de pedidos e seus itens.
 *
 * Este é o serviço mais complexo do sistema, lidando com operações que envolvem
 * múltiplas tabelas (orders e order_items) sem transações ACID do Cassandra.
 *
 * CONCEITOS CASSANDRA DEMONSTRADOS:
 * - Operações multi-tabela sem transações
 * - Denormalização: Calcular e armazenar totalAmount
 * - Chaves compostas: Necessidade de customer_id + order_date + order_id
 * - Queries eficientes: Uso correto de partition keys
 * - Limitações sem joins: Buscar itens requer query separada
 *
 * IMPORTANTE - SEM TRANSAÇÕES ACID:
 * Cassandra não oferece transações entre múltiplas tabelas!
 * Se salvar Order funcionar mas salvar OrderItems falhar, o Order
 * ficará sem itens (inconsistência).
 *
 * ESTRATÉGIAS PARA CONSISTÊNCIA:
 * 1. Ordem de operações: Salvar itens primeiro, depois order
 * 2. Retry logic: Tentar novamente em caso de falha
 * 3. Compensação: Deletar order se falhar ao salvar itens
 * 4. Event sourcing: Gravar eventos e processar assincronamente
 * 5. Saga pattern: Orquestrar operações distribuídas
 *
 * DIFERENÇAS DO JPA/SQL:
 * - Sem @Transactional: Não há rollback automático
 * - Sem cascade: Deletar Order não deleta OrderItems automaticamente
 * - Sem joins: Buscar order com items requer 2 queries
 * - Chave composta: Update/delete requer customer_id + order_date + order_id
 *
 * OPERAÇÕES COMPLEXAS:
 * - createOrder: Salva em 2 tabelas (orders e order_items)
 * - deleteOrder: Deleta de 2 tabelas (manual cascade)
 * - updateOrderStatus: Precisa buscar antes de atualizar (chave composta)
 *
 * @see br.com.unipds.ordersystemcassandra.model.Order
 * @see br.com.unipds.ordersystemcassandra.model.OrderItem
 * @see br.com.unipds.ordersystemcassandra.repository.OrderRepository
 * @see br.com.unipds.ordersystemcassandra.repository.OrderItemRepository
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    /**
     * Construtor com injeção de dependência de ambos os repositories.
     *
     * @param orderRepository     Repository para pedidos
     * @param orderItemRepository Repository para itens de pedido
     */
    public OrderService(OrderRepository orderRepository, OrderItemRepository orderItemRepository) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
    }

    /**
     * Cria um novo pedido com seus itens.
     *
     * Operação mais complexa do sistema: salva em 2 tabelas diferentes.
     *
     * PROCESSO:
     * 1. Gera orderId e orderDate se não fornecidos
     * 2. Define status como PENDING se não fornecido
     * 3. Calcula totalAmount somando subtotais dos itens
     * 4. Associa orderId a cada item
     * 5. Calcula subtotal de cada item
     * 6. Salva o pedido (order table)
     * 7. Salva cada item (order_items table)
     *
     * CASSANDRA - PROBLEMA DE CONSISTÊNCIA:
     * Se salvar Order funcionar mas falhar ao salvar items, teremos
     * um pedido sem itens (inconsistência). Não há rollback automático!
     *
     * MELHORIAS RECOMENDADAS:
     * - Validar que customer existe
     * - Validar que products existem e têm estoque
     * - Implementar retry logic
     * - Deletar order se falhar ao salvar items
     * - Usar batch statements do Cassandra (ainda não garante atomicidade entre tabelas)
     *
     * DENORMALIZAÇÃO:
     * - totalAmount é calculado e armazenado (redundante mas necessário)
     * - productName e unitPrice são copiados para OrderItem
     *
     * @param order Order com dados do pedido (sem orderId/orderDate/totalAmount)
     * @param items Lista de OrderItems (sem orderId/subtotal)
     * @return Order salvo com ID e totalAmount gerados
     */
    public Order createOrder(Order order, List<OrderItem> items) {
        log.info("Creating order for customer: {}", order.getCustomerId());

        // Gerar orderId e orderDate se não fornecidos
        if (order.getOrderId() == null) {
            order.setOrderId(UUID.randomUUID());
        }
        if (order.getOrderDate() == null) {
            order.setOrderDate(LocalDateTime.now());
        }
        if (order.getStatus() == null) {
            order.setStatus("PENDING");
        }

        // Calcular total do pedido e preparar itens
        BigDecimal total = items.stream()
                .map(item -> {
                    item.setOrderId(order.getOrderId());
                    item.calculateSubtotal();
                    return item.getSubtotal();
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        order.setTotalAmount(total);

        // Salvar pedido (tabela orders)
        Order savedOrder = orderRepository.save(order);
        log.info("Order created with id: {}", savedOrder.getOrderId());

        // Salvar itens do pedido (tabela order_items)
        // IMPORTANTE: Se falhar aqui, o Order ficará sem itens!
        items.forEach(orderItemRepository::save);
        log.info("Saved {} items for order {}", items.size(), savedOrder.getOrderId());

        return savedOrder;
    }

    /**
     * Busca todos os pedidos de um cliente.
     *
     * CASSANDRA: Query MUITO EFICIENTE - usa partition key (customer_id).
     * Todos os pedidos do cliente estão na mesma partição, ordenados por data.
     *
     * @param customerId UUID do cliente
     * @return Lista de pedidos do cliente, ordenados por data
     */
    public List<Order> getOrdersByCustomerId(UUID customerId) {
        log.info("Fetching orders for customer: {}", customerId);
        return orderRepository.findByCustomerId(customerId);
    }

    /**
     * Busca pedidos de um cliente por status.
     *
     * CASSANDRA: Query eficiente na partição, com ALLOW FILTERING para status.
     *
     * @param customerId UUID do cliente
     * @param status     Status do pedido (PENDING, PROCESSING, SHIPPED, etc)
     * @return Lista de pedidos do cliente com o status especificado
     */
    public List<Order> getOrdersByCustomerIdAndStatus(UUID customerId, String status) {
        log.info("Fetching orders for customer {} with status {}", customerId, status);
        return orderRepository.findByCustomerIdAndStatus(customerId, status);
    }

    /**
     * Busca pedidos de um cliente em um período de datas.
     *
     * CASSANDRA: Query MUITO EFICIENTE - usa partition key + range em clustering key.
     * Exemplo perfeito de modelagem Cassandra correta.
     *
     * @param customerId UUID do cliente
     * @param startDate  Data inicial do período
     * @param endDate    Data final do período
     * @return Lista de pedidos do cliente no período, ordenados por data
     */
    public List<Order> getOrdersByCustomerIdAndDateRange(UUID customerId, LocalDateTime startDate, LocalDateTime endDate) {
        log.info("Fetching orders for customer {} between {} and {}", customerId, startDate, endDate);
        return orderRepository.findByCustomerIdAndOrderDateBetween(customerId, startDate, endDate);
    }

    /**
     * Busca todos os pedidos por status (qualquer cliente).
     *
     * CASSANDRA: Query MUITO INEFICIENTE - full table scan!
     * Use apenas para relatórios administrativos ou datasets pequenos.
     *
     * @param status Status do pedido
     * @return Lista de TODOS os pedidos com esse status
     */
    public List<Order> getOrdersByStatus(String status) {
        log.info("Fetching all orders with status: {}", status);
        return orderRepository.findByStatus(status);
    }

    /**
     * Busca todos os itens de um pedido.
     *
     * CASSANDRA: Query MUITO EFICIENTE - usa partition key (order_id).
     *
     * IMPORTANTE: Sem joins! Para ter order + items, você precisa:
     * 1. Buscar o order: orderRepository.findByCustomerId(customerId)
     * 2. Buscar os items: orderItemRepository.findByOrderId(orderId)
     * 3. Combinar na aplicação
     *
     * @param orderId UUID do pedido
     * @return Lista de itens do pedido
     */
    public List<OrderItem> getOrderItems(UUID orderId) {
        log.info("Fetching items for order: {}", orderId);
        return orderItemRepository.findByOrderId(orderId);
    }

    /**
     * Atualiza o status de um pedido.
     *
     * CASSANDRA - COMPLEXIDADE DA CHAVE COMPOSTA:
     * Orders tem chave primária composta: (customer_id, order_date, order_id)
     * Não podemos atualizar apenas com order_id!
     * Precisamos buscar o pedido primeiro para ter todos os campos da chave.
     *
     * PROCESSO:
     * 1. Buscar todos os pedidos do cliente
     * 2. Filtrar na aplicação para achar o pedido específico
     * 3. Atualizar o status
     * 4. Salvar (precisa de customer_id, order_date e order_id)
     *
     * ALTERNATIVA EFICIENTE:
     * Se soubermos customer_id e order_date, seria mais rápido.
     * A API poderia receber esses campos adicionais.
     *
     * @param customerId UUID do cliente (partition key)
     * @param orderId    UUID do pedido
     * @param status     Novo status
     * @return Order atualizado
     * @throws RuntimeException se pedido não for encontrado
     */
    public Order updateOrderStatus(UUID customerId, UUID orderId, String status) {
        log.info("Updating order {} status to: {}", orderId, status);

        // Buscar pedido (precisa de customer_id porque é partition key)
        List<Order> orders = orderRepository.findByCustomerId(customerId);
        Order order = orders.stream()
                .filter(o -> o.getOrderId().equals(orderId))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Order not found"));

        order.setStatus(status);
        return orderRepository.save(order);
    }

    /**
     * Deleta um pedido e todos os seus itens.
     *
     * CASSANDRA - OPERAÇÃO MULTI-TABELA SEM CASCADE:
     * Cassandra não tem cascade delete! Precisamos deletar manualmente:
     * 1. Buscar e deletar todos os items (order_items table)
     * 2. Deletar o order (orders table)
     *
     * PROBLEMA DE CONSISTÊNCIA:
     * Se deletar items funcionar mas falhar ao deletar order,
     * teremos um pedido sem itens (órfão). Não há rollback!
     *
     * ORDEM RECOMENDADA:
     * Deletar itens primeiro, depois order. Se falhar no order,
     * é melhor ter pedido sem itens do que itens sem pedido.
     *
     * TOMBSTONES:
     * Cada delete cria um tombstone. Muitos deletes seguidos podem
     * degradar performance até a compaction.
     *
     * @param customerId UUID do cliente (partition key de orders)
     * @param orderId    UUID do pedido
     * @throws RuntimeException se pedido não for encontrado
     */
    public void deleteOrder(UUID customerId, UUID orderId) {
        log.info("Deleting order: {}", orderId);

        // Buscar o pedido (precisa de customer_id porque é partition key)
        List<Order> orders = orderRepository.findByCustomerId(customerId);
        Order order = orders.stream()
                .filter(o -> o.getOrderId().equals(orderId))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Order not found"));

        // Deletar itens do pedido (manual cascade)
        // IMPORTANTE: Se falhar aqui, order fica com items órfãos
        List<OrderItem> items = orderItemRepository.findByOrderId(orderId);
        items.forEach(orderItemRepository::delete);

        // Deletar pedido
        // IMPORTANTE: Se falhar aqui após deletar items, pedido fica órfão
        orderRepository.delete(order);
    }
}
