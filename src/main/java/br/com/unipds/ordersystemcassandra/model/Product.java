package br.com.unipds.ordersystemcassandra.model;

import org.springframework.data.cassandra.core.mapping.Column;
import org.springframework.data.cassandra.core.mapping.PrimaryKey;
import org.springframework.data.cassandra.core.mapping.Table;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.Objects;

/**
 * Entidade Cassandra que representa um produto no sistema de pedidos.
 *
 * Mapeamento para a tabela 'products' no banco de dados Cassandra.
 *
 * CONCEITOS CASSANDRA DEMONSTRADOS:
 * - @Table: Define o nome da tabela no keyspace do Cassandra
 * - @PrimaryKey: Define a chave primária simples (partition key)
 * - UUID como ID: Identificadores únicos ideais para sistemas distribuídos
 * - Denormalização: Produtos são entidades independentes sem relacionamentos
 * - Schema simples: Otimizado para leituras rápidas por chave primária
 *
 * DIFERENÇAS DO JPA/SQL:
 * - Sem @OneToMany: Cassandra não suporta relacionamentos, então não há ligação
 * direta com OrderItem
 * - Sem @GeneratedValue: UUIDs são gerados na aplicação
 * - Sem unique constraints: Campo 'name' não tem validação de unicidade no
 * banco
 * - Controle de estoque: Cassandra não oferece transações ACID completas para
 * controle de inventário
 *
 * PARTITION KEY:
 * - O ID (UUID) é a partition key que determina a distribuição dos dados no
 * cluster
 * - Buscas por ID são extremamente rápidas (O(1))
 * - Buscas por category ou outros campos requerem ALLOW FILTERING (mais lentas)
 *
 * MODELAGEM:
 * - Campo 'active' implementa soft delete (desativação lógica)
 * - Campo 'productName' é denormalizado em OrderItem para evitar joins
 * - Para buscas frequentes por categoria, considere tabela adicional
 * 'products_by_category'
 *
 * @see br.com.unipds.ordersystemcassandra.repository.ProductRepository
 * @see br.com.unipds.ordersystemcassandra.model.OrderItem
 */
@Table("products")
public class Product {

    /**
     * Identificador único do produto (chave primária).
     *
     * UUID (Universally Unique Identifier):
     * - Gerado pela aplicação usando UUID.randomUUID()
     * - Garante unicidade em sistemas distribuídos sem coordenação centralizada
     * - 128 bits: permite 2^128 combinações possíveis
     *
     * CASSANDRA: Este UUID é a partition key, determinando em qual nó
     * do cluster os dados deste produto serão armazenados.
     */
    @PrimaryKey
    private UUID id;

    /**
     * Nome do produto.
     *
     * IMPORTANTE: Cassandra não valida unicidade automaticamente.
     * Se precisar garantir nomes únicos, a validação deve ser feita na aplicação.
     */
    private String name;

    /**
     * Descrição detalhada do produto.
     */
    private String description;

    /**
     * Preço unitário do produto.
     *
     * BigDecimal é usado para precisão monetária, evitando erros de arredondamento
     * comuns com float/double.
     */
    private BigDecimal price;

    /**
     * Quantidade disponível em estoque.
     *
     * IMPORTANTE: Cassandra não oferece transações ACID completas.
     * Atualizações de estoque concorrentes podem causar inconsistências.
     * Considere usar operações atômicas ou lightweight transactions para controle
     * rigoroso.
     */
    @Column("stock")
    private Integer stockQuantity;

    /**
     * Categoria do produto (ex: Eletrônicos, Livros, Roupas).
     *
     * MODELAGEM CASSANDRA: Buscas frequentes por categoria devem usar
     * índice secundário ou tabela denormalizada 'products_by_category'
     * com partition key (category, product_id).
     */
    private String category;

    /**
     * Indica se o produto está ativo (disponível para venda).
     *
     * Implementa padrão de soft delete:
     * - true: produto ativo e disponível
     * - false: produto desativado (não deletado fisicamente)
     *
     * CASSANDRA: Deletar fisicamente é custoso (tombstones). Soft delete é
     * preferível.
     */
    private Boolean active;

    /**
     * Construtor padrão necessário para o Spring Data Cassandra.
     * O framework usa este construtor para instanciar objetos ao mapear dados do
     * Cassandra.
     */
    public Product() {
    }

    /**
     * Construtor completo com todos os campos incluindo ID.
     *
     * Útil para reconstruir objetos a partir de dados já persistidos
     * ou quando você já tem um UUID específico.
     *
     * @param id          ID único do produto
     * @param name        Nome do produto
     * @param description Descrição detalhada
     * @param price       Preço unitário
     * @param stock       Quantidade em estoque
     * @param category    Categoria do produto
     * @param active      Status de disponibilidade
     */
    public Product(UUID id, String name, String description, BigDecimal price, Integer stockQuantity, String category,
            Boolean active) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.price = price;
        this.stockQuantity = stockQuantity;
        this.category = category;
        this.active = active;
    }

    /**
     * Construtor de conveniência para criar um novo produto.
     *
     * Gera automaticamente um UUID e define o produto como ativo por padrão.
     * Use este construtor ao criar novos produtos via API.
     *
     * @param name        Nome do produto
     * @param description Descrição detalhada
     * @param price       Preço unitário
     * @param stock       Quantidade inicial em estoque
     * @param category    Categoria do produto
     */
    public Product(String name, String description, BigDecimal price, Integer stockQuantity, String category) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.description = description;
        this.price = price;
        this.stockQuantity = stockQuantity;
        this.category = category;
        this.active = true;
    }

    // ==================== Getters and Setters ====================

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public Integer getStockQuantity() {
        return stockQuantity;
    }

    public void setStockQuantity(Integer stockQuantity) {
        this.stockQuantity = stockQuantity;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    /**
     * Compara dois produtos com base em todos os campos.
     *
     * @param o Objeto a ser comparado
     * @return true se os produtos são iguais em todos os campos
     */
    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o == null || getClass() != o.getClass())
            return false;
        Product product = (Product) o;
        return Objects.equals(id, product.id) &&
                Objects.equals(name, product.name) &&
                Objects.equals(description, product.description) &&
                Objects.equals(price, product.price) &&
                Objects.equals(stockQuantity, product.stockQuantity) &&
                Objects.equals(category, product.category) &&
                Objects.equals(active, product.active);
    }

    /**
     * Gera o hash code baseado em todos os campos.
     * Deve ser consistente com equals().
     *
     * @return hash code do produto
     */
    @Override
    public int hashCode() {
        return Objects.hash(id, name, description, price, stockQuantity, category, active);
    }

    /**
     * Representação em String do produto com todos os campos.
     *
     * @return String formatada com os dados do produto
     */
    @Override
    public String toString() {
        return "Product{" +
                "id=" + id +
                ", name='" + name + '\'' +
                ", description='" + description + '\'' +
                ", price=" + price +
                ", stockQuantity=" + stockQuantity +
                ", category='" + category + '\'' +
                ", active=" + active +
                '}';
    }
}
