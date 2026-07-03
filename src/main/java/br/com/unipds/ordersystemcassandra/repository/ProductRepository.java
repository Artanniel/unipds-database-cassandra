package br.com.unipds.ordersystemcassandra.repository;

import br.com.unipds.ordersystemcassandra.model.Product;
import org.springframework.data.cassandra.repository.CassandraRepository;
import org.springframework.data.cassandra.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Repositório Spring Data Cassandra para a entidade Product.
 *
 * Fornece operações CRUD e queries customizadas para produtos.
 *
 * CONCEITOS CASSANDRA DEMONSTRADOS:
 * - @Query com CQL: Queries customizadas em Cassandra Query Language
 * - ALLOW FILTERING: Obrigatório para queries sem partition key
 * - Filtros compostos: WHERE com múltiplas condições (active AND category)
 * - Limitações de ordenação: Cassandra não suporta ORDER BY arbitrário
 *
 * DIFERENÇAS DO JPA/SQL:
 * - Sem ordenação (ORDER BY): Cassandra só ordena por clustering keys
 * - ALLOW FILTERING: Requerido para filtrar por campos não-chave
 * - Sem LIKE: Queries de texto parcial requerem índices especiais
 * - Sem COUNT eficiente: Contar registros requer ler todos os dados
 *
 * PERFORMANCE DAS QUERIES:
 * - findById(UUID): O(1) - Busca direta pela partition key (RÁPIDO)
 * - findAllActive(): O(n) - Full table scan com ALLOW FILTERING (LENTO)
 * - findByCategory(): O(n) - Full table scan com ALLOW FILTERING (LENTO)
 * - findActiveByCategoryOrderByPriceAsc(): O(n) - Ainda mais lento (2 filtros + sort na aplicação)
 *
 * IMPORTANTE - ORDENAÇÃO:
 * O método findActiveByCategoryOrderByPriceAsc() não ordena no Cassandra!
 * Cassandra só ordena por clustering keys. A ordenação por price acontece
 * na aplicação após recuperar os dados, o que é ineficiente.
 *
 * MODELAGEM RECOMENDADA:
 * Para queries frequentes por category, crie tabela denormalizada:
 * - products_by_category: partition key (category), clustering key (price, product_id)
 * - Permite ordenação eficiente por preço dentro de cada categoria
 * - Query seria: SELECT * FROM products_by_category WHERE category = ?
 *
 * Para listar apenas produtos ativos:
 * - products_active: apenas produtos com active=true
 * - Evita ALLOW FILTERING ao listar produtos disponíveis
 *
 * @see br.com.unipds.ordersystemcassandra.model.Product
 * @see br.com.unipds.ordersystemcassandra.service.ProductService
 */
@Repository
public interface ProductRepository extends CassandraRepository<Product, UUID> {

    /**
     * Busca todos os produtos ativos.
     *
     * CASSANDRA: SELECT * FROM products WHERE active = true ALLOW FILTERING
     *
     * PERFORMANCE: O(n) - Full table scan, percorre todos os produtos.
     * Active não é partition key, então Cassandra verifica cada registro.
     *
     * ALLOW FILTERING: Obrigatório porque 'active' não faz parte da chave primária.
     * Cassandra precisa escanear toda a tabela e filtrar os resultados.
     *
     * USO RECOMENDADO: OK para catálogos pequenos/médios (< 100k produtos).
     * Para catálogos grandes, considere tabela denormalizada 'products_active'.
     *
     * @return Lista de todos os produtos com active = true
     */
    @Query("SELECT * FROM products WHERE active = true ALLOW FILTERING")
    List<Product> findAllActive();

    /**
     * Busca produtos por categoria.
     *
     * CASSANDRA: SELECT * FROM products WHERE category = ? ALLOW FILTERING
     *
     * PERFORMANCE: O(n) - Full table scan com filtro.
     * Category não é partition key, então não aproveita a distribuição do cluster.
     *
     * MODELAGEM ALTERNATIVA EFICIENTE:
     * Criar tabela 'products_by_category':
     * - Partition key: category
     * - Clustering key: product_id (ou price para ordenação automática)
     * - Query seria: SELECT * FROM products_by_category WHERE category = ?
     * - Performance: O(1) + O(produtos na categoria)
     *
     * @param category Nome da categoria
     * @return Lista de produtos da categoria especificada
     */
    @Query("SELECT * FROM products WHERE category = ?0 ALLOW FILTERING")
    List<Product> findByCategory(String category);

    /**
     * Busca produtos ativos de uma categoria.
     *
     * CASSANDRA: SELECT * FROM products WHERE active = true AND category = ? ALLOW FILTERING
     *
     * PERFORMANCE: O(n) - Full table scan com dois filtros.
     * Mais lento que queries com um único filtro.
     *
     * IMPORTANTE - ORDENAÇÃO:
     * O nome do método sugere ORDER BY price ASC, mas Cassandra NÃO ordena!
     * Cassandra só ordena por clustering keys, e price não é clustering key aqui.
     * Spring Data pode ordenar em memória após recuperar os dados (ineficiente).
     *
     * MODELAGEM CORRETA PARA ORDENAÇÃO:
     * Tabela 'products_by_category' com:
     * - Partition key: (category)
     * - Clustering key: (price, product_id) ou (product_id)
     * - ORDER BY aconteceria automaticamente na clustering key
     *
     * CQL correto seria:
     * CREATE TABLE products_by_category (
     *     category text,
     *     price decimal,
     *     product_id uuid,
     *     ...outros campos...
     *     PRIMARY KEY (category, price, product_id)
     * )
     *
     * @param category Nome da categoria
     * @return Lista de produtos ativos da categoria (ordenação pode não funcionar como esperado)
     */
    @Query("SELECT * FROM products WHERE active = true AND category = ?0 ALLOW FILTERING")
    List<Product> findActiveByCategoryOrderByPriceAsc(String category);
}
