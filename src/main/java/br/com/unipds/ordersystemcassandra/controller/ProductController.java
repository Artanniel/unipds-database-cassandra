package br.com.unipds.ordersystemcassandra.controller;

import br.com.unipds.ordersystemcassandra.model.Product;
import br.com.unipds.ordersystemcassandra.service.ProductService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Controller REST para gerenciamento de produtos.
 *
 * Fornece endpoints HTTP para operações CRUD de produtos e consultas por categoria.
 *
 * ENDPOINTS DISPONÍVEIS:
 * - POST   /api/products                -> Criar produto
 * - GET    /api/products/{id}           -> Buscar produto por ID
 * - GET    /api/products                -> Listar todos produtos
 * - GET    /api/products/active         -> Listar apenas produtos ativos
 * - GET    /api/products/category/{category} -> Listar produtos por categoria
 * - PUT    /api/products/{id}           -> Atualizar produto
 * - PATCH  /api/products/{id}/deactivate -> Desativar produto (soft delete)
 * - DELETE /api/products/{id}           -> Deletar produto fisicamente
 *
 * CASSANDRA - PERFORMANCE:
 * - GET /{id}: Rápido (O(1))
 * - GET /active: Lento (O(n)) - ALLOW FILTERING
 * - GET /category/{category}: Lento (O(n)) - ALLOW FILTERING
 * - GET /: Lento (O(n)) - full table scan
 *
 * IMPORTANTE - SOFT DELETE:
 * Use PATCH /deactivate em vez de DELETE para manter histórico e evitar tombstones.
 *
 * @see br.com.unipds.ordersystemcassandra.model.Product
 * @see br.com.unipds.ordersystemcassandra.service.ProductService
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    /**
     * Construtor com injeção de dependência do ProductService.
     *
     * @param productService Service para lógica de negócio de produtos
     */
    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping
    public ResponseEntity<Product> createProduct(@RequestBody Product product) {
        Product created = productService.createProduct(product);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Product> getProductById(@PathVariable UUID id) {
        return productService.getProductById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping
    public ResponseEntity<List<Product>> getAllProducts() {
        return ResponseEntity.ok(productService.getAllProducts());
    }

    @GetMapping("/active")
    public ResponseEntity<List<Product>> getActiveProducts() {
        return ResponseEntity.ok(productService.getActiveProducts());
    }

    @GetMapping("/category/{category}")
    public ResponseEntity<List<Product>> getProductsByCategory(@PathVariable String category) {
        return ResponseEntity.ok(productService.getProductsByCategory(category));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Product> updateProduct(@PathVariable UUID id, @RequestBody Product product) {
        try {
            Product updated = productService.updateProduct(id, product);
            return ResponseEntity.ok(updated);
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<Void> deactivateProduct(@PathVariable UUID id) {
        try {
            productService.deactivateProduct(id);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(@PathVariable UUID id) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }
}
