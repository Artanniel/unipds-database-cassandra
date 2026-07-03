package br.com.unipds.ordersystemcassandra.dto;

import java.util.List;
import java.util.UUID;
import java.util.Objects;

/**
 * DTO (Data Transfer Object) para receber requisições de criação de pedidos via API REST.
 *
 * Este objeto representa os dados enviados pelo cliente ao criar um novo pedido.
 * Ele é convertido em entidades Order e OrderItem pelo OrderService.
 *
 * PROPÓSITO DOS DTOs:
 * - Desacoplar a API REST do modelo de dados Cassandra
 * - Validar e transformar dados antes de persistir
 * - Evitar expor detalhes internos do banco de dados
 * - Permitir evolução independente da API e do modelo
 *
 * DIFERENÇAS DA ENTIDADE ORDER:
 * - Não tem orderId, orderDate, totalAmount, status (gerados automaticamente)
 * - Contém lista de OrderItemRequest em vez de referências a OrderItems persistidos
 * - É imutável após validação (representa intenção do cliente)
 *
 * FLUXO DE CRIAÇÃO:
 * 1. Cliente envia POST /api/orders com JSON deste DTO
 * 2. Spring converte JSON para CreateOrderRequest
 * 3. Controller passa para OrderService
 * 4. Service valida, gera IDs/timestamps, calcula total
 * 5. Service cria e persiste Order e OrderItems no Cassandra
 *
 * EXEMPLO JSON:
 * {
 *   "customerId": "550e8400-e29b-41d4-a716-446655440000",
 *   "shippingAddress": "Rua das Flores, 123",
 *   "paymentMethod": "CREDIT_CARD",
 *   "notes": "Entregar após 18h",
 *   "items": [
 *     {
 *       "productId": "660e8400-e29b-41d4-a716-446655440000",
 *       "productName": "Notebook",
 *       "unitPrice": 2500.00,
 *       "quantity": 1,
 *       "notes": "Modelo 2024"
 *     }
 *   ]
 * }
 *
 * @see br.com.unipds.ordersystemcassandra.controller.OrderController
 * @see br.com.unipds.ordersystemcassandra.service.OrderService
 * @see br.com.unipds.ordersystemcassandra.dto.OrderItemRequest
 */
public class CreateOrderRequest {
    /**
     * ID do cliente que está fazendo o pedido.
     *
     * A aplicação deve validar se o cliente existe antes de criar o pedido.
     */
    private UUID customerId;

    /**
     * Endereço de entrega para este pedido.
     *
     * Pode ser diferente do endereço cadastrado do cliente.
     */
    private String shippingAddress;

    /**
     * Forma de pagamento escolhida.
     *
     * Ex: CREDIT_CARD, DEBIT_CARD, PIX, BOLETO
     */
    private String paymentMethod;

    /**
     * Observações ou instruções especiais para o pedido.
     */
    private String notes;

    /**
     * Lista de itens que compõem o pedido.
     *
     * Cada item especifica produto, quantidade, preço e observações.
     * Deve conter pelo menos 1 item.
     */
    private List<OrderItemRequest> items;

    /**
     * Construtor padrão para desserialização JSON.
     */
    public CreateOrderRequest() {
    }

    /**
     * Construtor completo para criar request programaticamente.
     *
     * @param customerId      ID do cliente
     * @param shippingAddress Endereço de entrega
     * @param paymentMethod   Forma de pagamento
     * @param notes           Observações
     * @param items           Lista de itens do pedido
     */
    public CreateOrderRequest(UUID customerId, String shippingAddress, String paymentMethod, String notes, List<OrderItemRequest> items) {
        this.customerId = customerId;
        this.shippingAddress = shippingAddress;
        this.paymentMethod = paymentMethod;
        this.notes = notes;
        this.items = items;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public void setCustomerId(UUID customerId) {
        this.customerId = customerId;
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

    public List<OrderItemRequest> getItems() {
        return items;
    }

    public void setItems(List<OrderItemRequest> items) {
        this.items = items;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CreateOrderRequest that = (CreateOrderRequest) o;
        return Objects.equals(customerId, that.customerId) &&
               Objects.equals(shippingAddress, that.shippingAddress) &&
               Objects.equals(paymentMethod, that.paymentMethod) &&
               Objects.equals(notes, that.notes) &&
               Objects.equals(items, that.items);
    }

    @Override
    public int hashCode() {
        return Objects.hash(customerId, shippingAddress, paymentMethod, notes, items);
    }

    @Override
    public String toString() {
        return "CreateOrderRequest{" +
                "customerId=" + customerId +
                ", shippingAddress='" + shippingAddress + '\'' +
                ", paymentMethod='" + paymentMethod + '\'' +
                ", notes='" + notes + '\'' +
                ", items=" + items +
                '}';
    }
}
