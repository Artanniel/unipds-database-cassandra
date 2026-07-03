package br.com.unipds.ordersystemcassandra.controller;

import br.com.unipds.ordersystemcassandra.dto.CreateOrderRequest;
import br.com.unipds.ordersystemcassandra.model.Order;
import br.com.unipds.ordersystemcassandra.model.OrderItem;
import br.com.unipds.ordersystemcassandra.model.Product;
import br.com.unipds.ordersystemcassandra.service.OrderService;
import br.com.unipds.ordersystemcassandra.service.ProductService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Controller REST para gerenciamento de pedidos e seus itens.
 *
 * Controller mais complexo do sistema, lidando com operações multi-tabela.
 *
 * ENDPOINTS DISPONÍVEIS:
 * - POST   /api/orders                          -> Criar pedido com itens
 * - GET    /api/orders/customer/{customerId}    -> Listar pedidos de um cliente
 * - GET    /api/orders/customer/{customerId}/status/{status} -> Pedidos por cliente e status
 * - GET    /api/orders/customer/{customerId}/date-range?startDate=...&endDate=... -> Pedidos por período
 * - GET    /api/orders/status/{status}          -> Todos pedidos por status (lento!)
 * - GET    /api/orders/{orderId}/items          -> Itens de um pedido
 * - PATCH  /api/orders/{customerId}/{orderId}/status?status=... -> Atualizar status
 * - DELETE /api/orders/{customerId}/{orderId}   -> Deletar pedido e itens
 *
 * CASSANDRA - PERFORMANCE:
 * - GET /customer/{customerId}: Rápido (O(1)) - usa partition key
 * - GET /customer/{customerId}/date-range: Rápido - usa partition key + clustering key
 * - GET /status/{status}: MUITO LENTO (O(n)) - full table scan, evite!
 * - GET /{orderId}/items: Rápido (O(1)) - usa partition key de order_items
 *
 * IMPORTANTE - CHAVE COMPOSTA:
 * Orders tem chave composta (customer_id, order_date, order_id).
 * Por isso, update e delete requerem customer_id no path.
 *
 * IMPORTANTE - SEM TRANSAÇÕES:
 * createOrder e deleteOrder operam em múltiplas tabelas sem transação.
 * Podem ocorrer inconsistências se houver falhas parciais.
 *
 * @see br.com.unipds.ordersystemcassandra.model.Order
 * @see br.com.unipds.ordersystemcassandra.model.OrderItem
 * @see br.com.unipds.ordersystemcassandra.dto.CreateOrderRequest
 * @see br.com.unipds.ordersystemcassandra.service.OrderService
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final ProductService productService;

    /**
     * Construtor com injeção de dependência do OrderService e ProductService.
     *
     * @param orderService Service para lógica de negócio de pedidos
     * @param productService Service para buscar dados de produtos
     */
    public OrderController(OrderService orderService, ProductService productService) {
        this.orderService = orderService;
        this.productService = productService;
    }

    @PostMapping
    public ResponseEntity<Order> createOrder(@RequestBody CreateOrderRequest request) {
        Order order = new Order();
        order.setCustomerId(request.getCustomerId());
        order.setShippingAddress(request.getShippingAddress());
        order.setPaymentMethod(request.getPaymentMethod());
        order.setNotes(request.getNotes());

        List<OrderItem> items = new ArrayList<>();
        for (var itemRequest : request.getItems()) {
            // Busca o produto para obter nome e preço atuais
            Product product = productService.getProductById(itemRequest.getProductId())
                    .orElseThrow(() -> new RuntimeException("Product not found: " + itemRequest.getProductId()));

            // Usa valores do DTO se fornecidos, caso contrário usa do produto
            String productName = itemRequest.getProductName() != null
                    ? itemRequest.getProductName()
                    : product.getName();
            BigDecimal unitPrice = itemRequest.getUnitPrice() != null
                    ? itemRequest.getUnitPrice()
                    : product.getPrice();

            OrderItem item = new OrderItem(
                    null, // orderId será definido no service
                    itemRequest.getProductId(),
                    productName,
                    unitPrice,
                    itemRequest.getQuantity(),
                    itemRequest.getNotes()
            );
            items.add(item);
        }

        Order created = orderService.createOrder(order, items);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<Order>> getOrdersByCustomer(@PathVariable UUID customerId) {
        return ResponseEntity.ok(orderService.getOrdersByCustomerId(customerId));
    }

    @GetMapping("/customer/{customerId}/status/{status}")
    public ResponseEntity<List<Order>> getOrdersByCustomerAndStatus(
            @PathVariable UUID customerId,
            @PathVariable String status) {
        return ResponseEntity.ok(orderService.getOrdersByCustomerIdAndStatus(customerId, status));
    }

    @GetMapping("/customer/{customerId}/date-range")
    public ResponseEntity<List<Order>> getOrdersByCustomerAndDateRange(
            @PathVariable UUID customerId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        return ResponseEntity.ok(orderService.getOrdersByCustomerIdAndDateRange(customerId, startDate, endDate));
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<List<Order>> getOrdersByStatus(@PathVariable String status) {
        return ResponseEntity.ok(orderService.getOrdersByStatus(status));
    }

    @GetMapping("/{orderId}/items")
    public ResponseEntity<List<OrderItem>> getOrderItems(@PathVariable UUID orderId) {
        return ResponseEntity.ok(orderService.getOrderItems(orderId));
    }

    @PatchMapping("/{customerId}/{orderId}/status")
    public ResponseEntity<Order> updateOrderStatus(
            @PathVariable UUID customerId,
            @PathVariable UUID orderId,
            @RequestParam String status) {
        try {
            Order updated = orderService.updateOrderStatus(customerId, orderId, status);
            return ResponseEntity.ok(updated);
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/{customerId}/{orderId}")
    public ResponseEntity<Void> deleteOrder(
            @PathVariable UUID customerId,
            @PathVariable UUID orderId) {
        try {
            orderService.deleteOrder(customerId, orderId);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }
}
