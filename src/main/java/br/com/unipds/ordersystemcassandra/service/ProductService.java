package br.com.unipds.ordersystemcassandra.service;

import br.com.unipds.ordersystemcassandra.model.Product;
import br.com.unipds.ordersystemcassandra.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Serviço de negócios para gerenciamento de produtos.
 *
 * Camada intermediária entre o controller e o repository, responsável por:
 * - Validação de regras de negócio de produtos
 * - Geração de IDs (UUIDs) para novos produtos
 * - Controle de status ativo/inativo (soft delete)
 * - Logging de operações
 *
 * CONCEITOS DEMONSTRADOS:
 * - Service Layer Pattern: Lógica de negócio separada da API e persistência
 * - Soft Delete: Desativação lógica (active=false) em vez de deleção física
 * - UUID Generation: IDs gerados na aplicação antes de persistir
 * - Logging: Rastreamento de operações para auditoria
 *
 * CASSANDRA - CONSIDERAÇÕES:
 * - Sem transações: Operações não são atômicas entre múltiplas entidades
 * - Controle de estoque: Não há garantia de consistência em updates concorrentes
 * - Queries lentas: findByCategory e findAllActive usam ALLOW FILTERING
 * - Soft delete preferível: Deleção física cria tombstones (custo de performance)
 *
 * IMPORTANTE - CONTROLE DE ESTOQUE:
 * Este serviço não implementa controle transacional de estoque.
 * Para produção com alta concorrência, considere:
 * - Lightweight Transactions (LWT): IF conditions no Cassandra
 * - Operações atômicas: UPDATE com counter columns
 * - Fila de mensagens: Processar vendas assincronamente
 * - Reserva temporária: Marcar estoque reservado separadamente
 *
 * VALIDAÇÕES RECOMENDADAS (não implementadas):
 * - Verificar nome duplicado antes de criar
 * - Validar preço positivo
 * - Validar estoque não negativo
 * - Verificar se produto tem pedidos antes de deletar
 *
 * @see br.com.unipds.ordersystemcassandra.model.Product
 * @see br.com.unipds.ordersystemcassandra.repository.ProductRepository
 * @see br.com.unipds.ordersystemcassandra.controller.ProductController
 */
@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository productRepository;

    /**
     * Construtor com injeção de dependência.
     *
     * @param productRepository Repository para acesso aos dados de produtos
     */
    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Cria um novo produto no sistema.
     *
     * Gera UUID se necessário e define active=true por padrão.
     *
     * CASSANDRA: save() funciona como upsert (insert ou update).
     *
     * @param product Objeto Product com dados do produto
     * @return Product persistido com ID gerado
     */
    public Product createProduct(Product product) {
        log.info("Creating product: {}", product.getName());
        if (product.getId() == null) {
            product.setId(UUID.randomUUID());
        }
        if (product.getActive() == null) {
            product.setActive(true);
        }
        return productRepository.save(product);
    }

    /**
     * Busca um produto por ID.
     *
     * CASSANDRA: Query eficiente (O(1)) - busca direta pela partition key.
     *
     * @param id UUID do produto
     * @return Optional contendo o produto se encontrado
     */
    public Optional<Product> getProductById(UUID id) {
        log.info("Fetching product by id: {}", id);
        return productRepository.findById(id);
    }

    /**
     * Busca todos os produtos (ativos e inativos).
     *
     * CASSANDRA: Query lenta (O(n)) - full table scan.
     *
     * @return Lista com todos os produtos
     */
    public List<Product> getAllProducts() {
        log.info("Fetching all products");
        return productRepository.findAll();
    }

    /**
     * Busca apenas produtos ativos (disponíveis para venda).
     *
     * CASSANDRA: Query lenta (O(n)) - usa ALLOW FILTERING.
     * Para catálogos grandes, considere tabela denormalizada 'products_active'.
     *
     * @return Lista de produtos com active=true
     */
    public List<Product> getActiveProducts() {
        log.info("Fetching all active products");
        return productRepository.findAllActive();
    }

    /**
     * Busca produtos por categoria.
     *
     * CASSANDRA: Query lenta (O(n)) - usa ALLOW FILTERING.
     * Para queries frequentes, crie tabela 'products_by_category'.
     *
     * @param category Nome da categoria
     * @return Lista de produtos da categoria
     */
    public List<Product> getProductsByCategory(String category) {
        log.info("Fetching products by category: {}", category);
        return productRepository.findByCategory(category);
    }

    /**
     * Atualiza os dados de um produto existente.
     *
     * CASSANDRA: Busca produto (O(1)), depois salva (upsert).
     * Sem transação - pode haver inconsistência se falhar no meio.
     *
     * @param id             UUID do produto a atualizar
     * @param productDetails Novos dados do produto
     * @return Product atualizado
     * @throws RuntimeException se produto não for encontrado
     */
    public Product updateProduct(UUID id, Product productDetails) {
        log.info("Updating product: {}", id);
        Optional<Product> existingProduct = productRepository.findById(id);
        if (existingProduct.isPresent()) {
            Product product = existingProduct.get();
            product.setName(productDetails.getName());
            product.setDescription(productDetails.getDescription());
            product.setPrice(productDetails.getPrice());
            product.setStockQuantity(productDetails.getStockQuantity());
            product.setCategory(productDetails.getCategory());
            product.setActive(productDetails.getActive());
            return productRepository.save(product);
        }
        throw new RuntimeException("Product not found with id: " + id);
    }

    /**
     * Deleta fisicamente um produto do sistema.
     *
     * CASSANDRA: Cria tombstone (marcador de deleção).
     * Tombstones tem custo de performance até serem compactadas.
     *
     * RECOMENDAÇÃO: Use deactivateProduct() em vez de delete.
     *
     * @param id UUID do produto a deletar
     */
    public void deleteProduct(UUID id) {
        log.info("Deleting product: {}", id);
        productRepository.deleteById(id);
    }

    /**
     * Desativa um produto (soft delete).
     *
     * Define active=false em vez de deletar fisicamente.
     * Produto não aparece em buscas de produtos ativos, mas mantém histórico.
     *
     * VANTAGENS SOFT DELETE:
     * - Mantém histórico de pedidos intacto
     * - Evita tombstones do Cassandra
     * - Permite reativar produto depois
     * - Melhor performance que deleção física
     *
     * @param id UUID do produto a desativar
     * @throws RuntimeException se produto não for encontrado
     */
    public void deactivateProduct(UUID id) {
        log.info("Deactivating product: {}", id);
        Optional<Product> product = productRepository.findById(id);
        if (product.isPresent()) {
            Product p = product.get();
            p.setActive(false);
            productRepository.save(p);
        } else {
            throw new RuntimeException("Product not found with id: " + id);
        }
    }
}
