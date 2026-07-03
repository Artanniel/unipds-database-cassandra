package br.com.unipds.ordersystemcassandra.model;

import org.springframework.data.cassandra.core.cql.PrimaryKeyType;
import org.springframework.data.cassandra.core.mapping.PrimaryKeyColumn;
import org.springframework.data.cassandra.core.mapping.Table;
import org.springframework.data.cassandra.core.mapping.Column;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.Objects;

/**
 * Entidade Cassandra que representa um pedido no sistema.
 *
 * Mapeamento para a tabela 'orders' no banco de dados Cassandra.
 *
 * CONCEITOS CASSANDRA DEMONSTRADOS:
 * - @PrimaryKeyColumn: Define chave primária composta (partition key + clustering keys)
 * - Partition Key: customer_id determina a distribuição dos dados no cluster
 * - Clustering Keys: order_date e order_id determinam ordenação e unicidade dentro da partição
 * - Modelagem orientada a queries: Schema projetado para buscar "pedidos de um cliente"
 * - Denormalização: Dados do endereço e forma de pagamento são duplicados (sem joins)
 *
 * DIFERENÇAS DO JPA/SQL:
 * - Sem @ManyToOne: Não há relacionamento com Customer, apenas customer_id
 * - Sem @OneToMany: Itens do pedido ficam em tabela separada (order_items)
 * - Chave composta: customer_id + order_date + order_id (não apenas order_id)
 * - Sem auto-increment: IDs são UUIDs gerados na aplicação
 *
 * PARTITION KEY (customer_id):
 * - Todos os pedidos de um cliente ficam na mesma partição (mesmo nó do cluster)
 * - Permite query eficiente: "buscar todos pedidos do cliente X"
 * - IMPORTANTE: Clientes com muitos pedidos podem criar partições grandes (hot partition)
 *
 * CLUSTERING KEYS (order_date, order_id):
 * - order_date: Permite ordenação cronológica dos pedidos e queries por período
 * - order_id: Garante unicidade quando há múltiplos pedidos na mesma data/hora
 * - Ordenação natural: pedidos ficam ordenados por data dentro de cada partição
 *
 * PADRÕES DE QUERY EFICIENTES:
 * - Por cliente: WHERE customer_id = ? (usa partition key)
 * - Por cliente e período: WHERE customer_id = ? AND order_date >= ? AND order_date <= ?
 * - Por cliente e status: WHERE customer_id = ? AND status = ? ALLOW FILTERING
 *
 * PADRÕES DE QUERY INEFICIENTES:
 * - Por status global: WHERE status = ? ALLOW FILTERING (full table scan)
 * - Por order_id sem customer_id: Requer busca em todas as partições
 *
 * MODELAGEM ALTERNATIVA:
 * Para buscar pedidos por status frequentemente, considere tabela adicional
 * 'orders_by_status' com partition key (status, order_date, order_id).
 *
 * @see br.com.unipds.ordersystemcassandra.repository.OrderRepository
 * @see br.com.unipds.ordersystemcassandra.model.OrderItem
 * @see br.com.unipds.ordersystemcassandra.model.Customer
 */
@Table("orders")
public class Order {

    /**
     * ID do cliente que fez o pedido (partition key).
     *
     * CASSANDRA PARTITION KEY:
     * - Este campo determina em qual nó do cluster os dados são armazenados
     * - Todos os pedidos de um cliente ficam juntos (mesma partição)
     * - Permite query eficiente: "buscar pedidos do cliente X"
     * - Query sem customer_id requer busca em todas as partições (lento)
     *
     * IMPORTANTE: Não há relacionamento (@ManyToOne) com Customer.
     * É apenas um UUID referenciando o cliente. A aplicação deve validar
     * que o cliente existe antes de criar o pedido.
     */
    @PrimaryKeyColumn(name = "customer_id", ordinal = 0, type = PrimaryKeyType.PARTITIONED)
    private UUID customerId;

    /**
     * Data e hora do pedido (primeira clustering key).
     *
     * CASSANDRA CLUSTERING KEY:
     * - Determina a ordenação dos pedidos dentro de cada partição
     * - Pedidos ficam ordenados por data automaticamente
     * - Permite queries eficientes por período: order_date >= X AND order_date <= Y
     * - ordinal = 1: é a primeira chave de ordenação
     *
     * MODELAGEM: Usar timestamp como clustering key é ideal para dados temporais
     * que são frequentemente consultados por período.
     */
    @PrimaryKeyColumn(name = "order_date", ordinal = 1, type = PrimaryKeyType.CLUSTERED)
    private LocalDateTime orderDate;

    /**
     * ID único do pedido (segunda clustering key).
     *
     * CASSANDRA CLUSTERING KEY:
     * - Garante unicidade quando múltiplos pedidos têm a mesma data/hora
     * - ordinal = 2: é a segunda chave de ordenação (depois de order_date)
     * - UUID randomizado evita colisões mesmo com alta concorrência
     *
     * IMPORTANTE: A chave primária completa é (customer_id, order_date, order_id).
     * Para atualizar ou deletar, você precisa fornecer TODOS estes campos.
     */
    @PrimaryKeyColumn(name = "order_id", ordinal = 2, type = PrimaryKeyType.CLUSTERED)
    private UUID orderId;

    /**
     * Status atual do pedido.
     *
     * Valores possíveis:
     * - PENDING: Pedido criado, aguardando processamento
     * - PROCESSING: Pedido em preparação
     * - SHIPPED: Pedido enviado
     * - DELIVERED: Pedido entregue
     * - CANCELLED: Pedido cancelado
     *
     * CASSANDRA: Buscar por status requer ALLOW FILTERING (lento).
     * Para queries frequentes por status, crie tabela denormalizada
     * 'orders_by_status' com partition key (status).
     */
    private String status;

    /**
     * Valor total do pedido.
     *
     * Calculado somando os subtotais de todos os itens do pedido.
     * BigDecimal garante precisão monetária.
     *
     * DENORMALIZAÇÃO: Este valor é redundante (poderia ser calculado
     * dos itens), mas é armazenado para evitar queries adicionais.
     */
    @Column("total_amount")
    private BigDecimal totalAmount;

    /**
     * Endereço de entrega do pedido.
     *
     * DENORMALIZAÇÃO: Este dado pode ser diferente do endereço cadastrado
     * do cliente, e é armazenado diretamente no pedido (sem normalização).
     */
    @Column("shipping_address")
    private String shippingAddress;

    /**
     * Forma de pagamento utilizada.
     *
     * Ex: CREDIT_CARD, DEBIT_CARD, PIX, BOLETO, etc.
     */
    @Column("payment_method")
    private String paymentMethod;

    /**
     * Observações ou instruções especiais do pedido.
     */
    private String notes;

    /**
     * Construtor padrão necessário para o Spring Data Cassandra.
     * O framework usa este construtor para instanciar objetos ao mapear dados do Cassandra.
     */
    public Order() {
    }

    /**
     * Construtor completo com todos os campos incluindo chaves primárias.
     *
     * Útil para reconstruir objetos a partir de dados já persistidos.
     *
     * @param customerId      ID do cliente (partition key)
     * @param orderDate       Data e hora do pedido (clustering key)
     * @param orderId         ID único do pedido (clustering key)
     * @param status          Status do pedido
     * @param totalAmount     Valor total do pedido
     * @param shippingAddress Endereço de entrega
     * @param paymentMethod   Forma de pagamento
     * @param notes           Observações
     */
    public Order(UUID customerId, LocalDateTime orderDate, UUID orderId, String status, BigDecimal totalAmount, String shippingAddress, String paymentMethod, String notes) {
        this.customerId = customerId;
        this.orderDate = orderDate;
        this.orderId = orderId;
        this.status = status;
        this.totalAmount = totalAmount;
        this.shippingAddress = shippingAddress;
        this.paymentMethod = paymentMethod;
        this.notes = notes;
    }

    /**
     * Construtor de conveniência para criar um novo pedido.
     *
     * Gera automaticamente orderId (UUID) e orderDate (timestamp atual).
     * Use este construtor ao criar novos pedidos via API.
     *
     * @param customerId      ID do cliente que está fazendo o pedido
     * @param status          Status inicial (geralmente "PENDING")
     * @param totalAmount     Valor total do pedido
     * @param shippingAddress Endereço de entrega
     * @param paymentMethod   Forma de pagamento escolhida
     * @param notes           Observações ou instruções especiais
     */
    public Order(UUID customerId, String status, BigDecimal totalAmount, String shippingAddress, String paymentMethod, String notes) {
        this.customerId = customerId;
        this.orderId = UUID.randomUUID();
        this.orderDate = LocalDateTime.now();
        this.status = status;
        this.totalAmount = totalAmount;
        this.shippingAddress = shippingAddress;
        this.paymentMethod = paymentMethod;
        this.notes = notes;
    }

    // ==================== Getters and Setters ====================

    public UUID getCustomerId() {
        return customerId;
    }

    public void setCustomerId(UUID customerId) {
        this.customerId = customerId;
    }

    public LocalDateTime getOrderDate() {
        return orderDate;
    }

    public void setOrderDate(LocalDateTime orderDate) {
        this.orderDate = orderDate;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public void setOrderId(UUID orderId) {
        this.orderId = orderId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public String getShippingAddress() {
        return shippingAddress;
    }

    public void setShippingAddress(String shippingAddress) {
        this.shippingAddress = shippingAddress;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    /**
     * Compara dois pedidos com base em todos os campos.
     *
     * @param o Objeto a ser comparado
     * @return true se os pedidos são iguais em todos os campos
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Order order = (Order) o;
        return Objects.equals(customerId, order.customerId) &&
               Objects.equals(orderDate, order.orderDate) &&
               Objects.equals(orderId, order.orderId) &&
               Objects.equals(status, order.status) &&
               Objects.equals(totalAmount, order.totalAmount) &&
               Objects.equals(shippingAddress, order.shippingAddress) &&
               Objects.equals(paymentMethod, order.paymentMethod) &&
               Objects.equals(notes, order.notes);
    }

    /**
     * Gera o hash code baseado em todos os campos.
     * Deve ser consistente com equals().
     *
     * @return hash code do pedido
     */
    @Override
    public int hashCode() {
        return Objects.hash(customerId, orderDate, orderId, status, totalAmount, shippingAddress, paymentMethod, notes);
    }

    /**
     * Representação em String do pedido com todos os campos.
     *
     * @return String formatada com os dados do pedido
     */
    @Override
    public String toString() {
        return "Order{" +
                "customerId=" + customerId +
                ", orderDate=" + orderDate +
                ", orderId=" + orderId +
                ", status='" + status + '\'' +
                ", totalAmount=" + totalAmount +
                ", shippingAddress='" + shippingAddress + '\'' +
                ", paymentMethod='" + paymentMethod + '\'' +
                ", notes='" + notes + '\'' +
                '}';
    }
}
