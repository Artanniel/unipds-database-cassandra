package br.com.unipds.ordersystemcassandra.dto;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.Objects;

/**
 * DTO (Data Transfer Object) para receber itens de pedido via API REST.
 *
 * Representa um item individual dentro de um CreateOrderRequest.
 * É convertido em uma entidade OrderItem pelo OrderService.
 *
 * PROPÓSITO:
 * - Encapsular dados de um produto sendo adicionado ao pedido
 * - Validar quantidade, preço e referência ao produto
 * - Permitir que o cliente especifique observações por item
 * - Desacoplar a API do modelo interno de OrderItem
 *
 * DIFERENÇAS DA ENTIDADE ORDERITEM:
 * - Não tem orderId (será associado ao criar o pedido)
 * - Não tem subtotal (calculado automaticamente no service)
 * - Cliente fornece productName e unitPrice (podem vir do Product ou ser customizados)
 *
 * FLUXO DE PROCESSAMENTO:
 * 1. Cliente envia item como parte do CreateOrderRequest
 * 2. Service valida se productId existe e está ativo
 * 3. Service pode buscar productName e unitPrice atuais de Product
 * 4. Service calcula subtotal (unitPrice * quantity)
 * 5. Service cria OrderItem e persiste no Cassandra
 *
 * DENORMALIZAÇÃO:
 * O cliente envia productName e unitPrice para permitir flexibilidade:
 * - Usar preço promocional diferente do preço cadastrado
 * - Capturar nome do produto no momento da compra
 * - Evitar query adicional para buscar dados do produto
 *
 * VALIDAÇÕES RECOMENDADAS:
 * - productId não pode ser nulo
 * - quantity deve ser maior que zero
 * - unitPrice deve ser maior ou igual a zero
 * - productName não pode ser vazio
 *
 * EXEMPLO JSON:
 * {
 *   "productId": "660e8400-e29b-41d4-a716-446655440000",
 *   "productName": "Notebook Dell Inspiron",
 *   "unitPrice": 2500.00,
 *   "quantity": 2,
 *   "notes": "Embrulhar para presente"
 * }
 *
 * @see br.com.unipds.ordersystemcassandra.dto.CreateOrderRequest
 * @see br.com.unipds.ordersystemcassandra.model.OrderItem
 * @see br.com.unipds.ordersystemcassandra.service.OrderService
 */
public class OrderItemRequest {
    /**
     * ID do produto a ser adicionado ao pedido.
     *
     * A aplicação deve validar se o produto existe e está ativo.
     */
    private UUID productId;

    /**
     * Nome do produto no momento da compra.
     *
     * Geralmente copiado de Product, mas pode ser customizado.
     * Este nome será denormalizado em OrderItem para histórico.
     */
    private String productName;

    /**
     * Preço unitário do produto para este pedido.
     *
     * Normalmente é o preço atual do Product, mas pode ser:
     * - Preço promocional
     * - Desconto personalizado
     * - Preço negociado
     *
     * BigDecimal garante precisão monetária.
     */
    private BigDecimal unitPrice;

    /**
     * Quantidade de unidades do produto.
     *
     * Deve ser maior que zero.
     */
    private Integer quantity;

    /**
     * Observações específicas para este item.
     *
     * Ex: "Sem cebola", "Tamanho GG", "Embrulhar para presente"
     */
    private String notes;

    /**
     * Construtor padrão para desserialização JSON.
     */
    public OrderItemRequest() {
    }

    /**
     * Construtor completo para criar item programaticamente.
     *
     * @param productId   ID do produto
     * @param productName Nome do produto
     * @param unitPrice   Preço unitário
     * @param quantity    Quantidade
     * @param notes       Observações
     */
    public OrderItemRequest(UUID productId, String productName, BigDecimal unitPrice, Integer quantity, String notes) {
        this.productId = productId;
        this.productName = productName;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.notes = notes;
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

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        OrderItemRequest that = (OrderItemRequest) o;
        return Objects.equals(productId, that.productId) &&
               Objects.equals(productName, that.productName) &&
               Objects.equals(unitPrice, that.unitPrice) &&
               Objects.equals(quantity, that.quantity) &&
               Objects.equals(notes, that.notes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(productId, productName, unitPrice, quantity, notes);
    }

    @Override
    public String toString() {
        return "OrderItemRequest{" +
                "productId=" + productId +
                ", productName='" + productName + '\'' +
                ", unitPrice=" + unitPrice +
                ", quantity=" + quantity +
                ", notes='" + notes + '\'' +
                '}';
    }
}
