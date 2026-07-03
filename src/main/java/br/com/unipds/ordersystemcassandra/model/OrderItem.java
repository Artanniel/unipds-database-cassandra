package br.com.unipds.ordersystemcassandra.model;

import org.springframework.data.cassandra.core.cql.PrimaryKeyType;
import org.springframework.data.cassandra.core.mapping.PrimaryKeyColumn;
import org.springframework.data.cassandra.core.mapping.Table;
import org.springframework.data.cassandra.core.mapping.Column;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.Objects;

/**
 * Entidade Cassandra que representa um item de pedido no sistema.
 *
 * Mapeamento para a tabela 'order_items' no banco de dados Cassandra.
 *
 * CONCEITOS CASSANDRA DEMONSTRADOS:
 * - @PrimaryKeyColumn: Chave primária composta (partition key + clustering key)
 * - Partition Key: order_id agrupa todos os itens de um pedido
 * - Clustering Key: product_id identifica cada produto dentro do pedido
 * - Denormalização: productName e unitPrice são duplicados (não há joins)
 * - Modelagem orientada a queries: Schema projetado para "buscar itens de um pedido"
 *
 * DIFERENÇAS DO JPA/SQL:
 * - Sem @ManyToOne: Não há relacionamento com Order ou Product
 * - Chave composta: (order_id, product_id) em vez de ID auto-increment
 * - Denormalização obrigatória: productName armazenado aqui (sem join com products)
 * - Sem cascade: Deletar Order não deleta automaticamente seus itens
 *
 * PARTITION KEY (order_id):
 * - Todos os itens de um pedido ficam na mesma partição (mesmo nó)
 * - Permite query eficiente: "buscar todos itens do pedido X"
 * - Query sem order_id requer busca em todas as partições (ineficiente)
 *
 * CLUSTERING KEY (product_id):
 * - Identifica unicamente cada produto dentro de um pedido
 * - Previne duplicação: mesmo produto não pode aparecer duas vezes no mesmo pedido
 * - Para adicionar mais unidades do mesmo produto, atualizar quantity
 *
 * DENORMALIZAÇÃO:
 * - productName: Copiado de Product para evitar join ao listar itens
 * - unitPrice: Preço no momento da compra (pode diferir do preço atual)
 * - subtotal: Calculado (unitPrice * quantity), armazenado por conveniência
 *
 * IMPORTANTE: Se o preço do produto mudar, pedidos antigos mantêm o preço original.
 * Esta é uma vantagem da denormalização em Cassandra.
 *
 * @see br.com.unipds.ordersystemcassandra.repository.OrderItemRepository
 * @see br.com.unipds.ordersystemcassandra.model.Order
 * @see br.com.unipds.ordersystemcassandra.model.Product
 */
@Table("order_items")
public class OrderItem {

    /**
     * ID do pedido ao qual este item pertence (partition key).
     *
     * CASSANDRA PARTITION KEY:
     * - Determina em qual nó do cluster os dados são armazenados
     * - Todos os itens de um pedido ficam juntos (mesma partição)
     * - Permite query eficiente: "buscar itens do pedido X"
     * - Query sem order_id requer full table scan (muito lento)
     *
     * IMPORTANTE: Não há relacionamento (@ManyToOne) com Order.
     * É apenas um UUID referenciando o pedido.
     */
    @PrimaryKeyColumn(name = "order_id", ordinal = 0, type = PrimaryKeyType.PARTITIONED)
    private UUID orderId;

    /**
     * ID do produto neste item (clustering key).
     *
     * CASSANDRA CLUSTERING KEY:
     * - Identifica unicamente o produto dentro de um pedido
     * - Previne duplicatas: mesmo produto não pode aparecer duas vezes
     * - ordinal = 1: determina ordenação dentro da partição
     *
     * CHAVE PRIMÁRIA COMPOSTA: (order_id, product_id)
     * Para atualizar ou deletar, você precisa fornecer AMBOS os campos.
     */
    @PrimaryKeyColumn(name = "product_id", ordinal = 1, type = PrimaryKeyType.CLUSTERED)
    private UUID productId;

    /**
     * Nome do produto no momento da compra.
     *
     * DENORMALIZAÇÃO: Este campo é copiado de Product para evitar joins.
     * Mesmo que o nome do produto mude depois, o histórico de pedidos
     * mantém o nome original.
     *
     * VANTAGEM: Histórico imutável - pedidos antigos não são afetados por
     * mudanças no cadastro de produtos.
     */
    @Column("product_name")
    private String productName;

    /**
     * Preço unitário do produto no momento da compra.
     *
     * DENORMALIZAÇÃO: Armazena o preço histórico, não o preço atual.
     * Se o preço do produto aumentar ou diminuir depois, pedidos antigos
     * mantêm o preço original da compra.
     *
     * BigDecimal garante precisão monetária (evita erros de float).
     */
    @Column("unit_price")
    private BigDecimal unitPrice;

    /**
     * Quantidade de unidades do produto neste item.
     *
     * Para adicionar mais unidades do mesmo produto a um pedido existente,
     * atualize este campo em vez de criar um novo OrderItem (product_id é unique).
     */
    private Integer quantity;

    /**
     * Subtotal deste item (unitPrice * quantity).
     *
     * DENORMALIZAÇÃO: Valor calculado que é armazenado por conveniência.
     * Evita recalcular ao exibir itens do pedido.
     *
     * Calculado automaticamente pelo método calculateSubtotal().
     */
    private BigDecimal subtotal;

    /**
     * Observações específicas deste item.
     *
     * Ex: "Sem cebola", "Embrulhar para presente", etc.
     */
    private String notes;

    /**
     * Construtor padrão necessário para o Spring Data Cassandra.
     * O framework usa este construtor para instanciar objetos ao mapear dados do Cassandra.
     */
    public OrderItem() {
    }

    /**
     * Construtor completo com todos os campos incluindo subtotal pré-calculado.
     *
     * Útil para reconstruir objetos a partir de dados já persistidos.
     *
     * @param orderId     ID do pedido (partition key)
     * @param productId   ID do produto (clustering key)
     * @param productName Nome do produto (denormalizado)
     * @param unitPrice   Preço unitário no momento da compra
     * @param quantity    Quantidade de unidades
     * @param subtotal    Subtotal pré-calculado
     * @param notes       Observações do item
     */
    public OrderItem(UUID orderId, UUID productId, String productName, BigDecimal unitPrice, Integer quantity, BigDecimal subtotal, String notes) {
        this.orderId = orderId;
        this.productId = productId;
        this.productName = productName;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.subtotal = subtotal;
        this.notes = notes;
    }

    /**
     * Construtor de conveniência para criar um novo item de pedido.
     *
     * Calcula automaticamente o subtotal (unitPrice * quantity).
     * Use este construtor ao adicionar itens a um pedido via API.
     *
     * @param orderId     ID do pedido ao qual este item pertence
     * @param productId   ID do produto sendo comprado
     * @param productName Nome do produto (copiado de Product)
     * @param unitPrice   Preço unitário atual do produto
     * @param quantity    Quantidade de unidades compradas
     * @param notes       Observações específicas deste item
     */
    public OrderItem(UUID orderId, UUID productId, String productName, BigDecimal unitPrice, Integer quantity, String notes) {
        this.orderId = orderId;
        this.productId = productId;
        this.productName = productName;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.subtotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
        this.notes = notes;
    }

    // ==================== Getters and Setters ====================

    public UUID getOrderId() {
        return orderId;
    }

    public void setOrderId(UUID orderId) {
        this.orderId = orderId;
    }

    public UUID getProductId() {
        return productId;
    }

    public void setProductId(UUID productId) {
        this.productId = productId;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public void setSubtotal(BigDecimal subtotal) {
        this.subtotal = subtotal;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    /**
     * Calcula o subtotal deste item baseado no preço unitário e quantidade.
     *
     * subtotal = unitPrice * quantity
     *
     * Use este método após modificar unitPrice ou quantity para
     * manter o subtotal sincronizado.
     */
    public void calculateSubtotal() {
        this.subtotal = this.unitPrice.multiply(BigDecimal.valueOf(this.quantity));
    }

    /**
     * Compara dois itens de pedido com base em todos os campos.
     *
     * @param o Objeto a ser comparado
     * @return true se os itens são iguais em todos os campos
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        OrderItem orderItem = (OrderItem) o;
        return Objects.equals(orderId, orderItem.orderId) &&
               Objects.equals(productId, orderItem.productId) &&
               Objects.equals(productName, orderItem.productName) &&
               Objects.equals(unitPrice, orderItem.unitPrice) &&
               Objects.equals(quantity, orderItem.quantity) &&
               Objects.equals(subtotal, orderItem.subtotal) &&
               Objects.equals(notes, orderItem.notes);
    }

    /**
     * Gera o hash code baseado em todos os campos.
     * Deve ser consistente com equals().
     *
     * @return hash code do item de pedido
     */
    @Override
    public int hashCode() {
        return Objects.hash(orderId, productId, productName, unitPrice, quantity, subtotal, notes);
    }

    /**
     * Representação em String do item de pedido com todos os campos.
     *
     * @return String formatada com os dados do item
     */
    @Override
    public String toString() {
        return "OrderItem{" +
                "orderId=" + orderId +
                ", productId=" + productId +
                ", productName='" + productName + '\'' +
                ", unitPrice=" + unitPrice +
                ", quantity=" + quantity +
                ", subtotal=" + subtotal +
                ", notes='" + notes + '\'' +
                '}';
    }
}
