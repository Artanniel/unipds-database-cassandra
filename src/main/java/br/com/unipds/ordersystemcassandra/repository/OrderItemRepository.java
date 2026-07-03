package br.com.unipds.ordersystemcassandra.repository;

import br.com.unipds.ordersystemcassandra.model.OrderItem;
import org.springframework.data.cassandra.repository.CassandraRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Repositório Spring Data Cassandra para a entidade OrderItem.
 *
 * Este repositório demonstra a modelagem mais simples e eficiente possível
 * em Cassandra: query única pela partition key.
 *
 * CONCEITOS CASSANDRA DEMONSTRADOS:
 * - Query perfeita: 100% eficiente usando apenas partition key
 * - Modelagem orientada a query: Schema projetado para "buscar itens de um pedido"
 * - Simplicidade: Apenas um método de consulta necessário
 *
 * MODELAGEM DA TABELA ORDER_ITEMS:
 * - Partition key: order_id (agrupa todos os itens de um pedido)
 * - Clustering key: product_id (identifica cada produto no pedido)
 * - Resultado: Todos os itens de um pedido ficam juntos na mesma partição
 *
 * PERFORMANCE:
 * - findByOrderId: O(1) para localizar partição + O(itens do pedido) - PERFEITO!
 * - Não há queries lentas neste repositório!
 *
 * DIFERENÇAS DO JPA/SQL:
 * - Sem @ManyToOne: Não há relacionamento com Order ou Product
 * - Sem cascade: Deletar Order não deleta automaticamente os itens
 * - Sem join: Não pode fazer JOIN para buscar dados de Order ou Product
 * - Chave composta: Precisa order_id + product_id para update/delete
 *
 * IMPORTANTE - OPERAÇÃO MANUAL DE DELETE:
 * Como Cassandra não tem cascade, ao deletar um pedido você deve:
 * 1. Buscar os itens: findByOrderId(orderId)
 * 2. Deletar cada item: orderItemRepository.delete(item)
 * 3. Depois deletar o pedido
 *
 * Veja exemplo em OrderService.deleteOrder()
 *
 * POR QUE NÃO HÁ MAIS QUERIES?
 * A modelagem está correta! Queries comuns são:
 * - "Buscar itens do pedido X" -> findByOrderId (eficiente!)
 *
 * Queries NÃO suportadas eficientemente (precisariam ALLOW FILTERING):
 * - "Buscar todos os pedidos que contêm o produto X" -> full table scan
 * - "Buscar itens por preço" -> full table scan
 *
 * Para essas queries, criar tabelas denormalizadas:
 * - order_items_by_product: partition key (product_id)
 * - order_items_by_price_range: partition key (price_range)
 *
 * @see br.com.unipds.ordersystemcassandra.model.OrderItem
 * @see br.com.unipds.ordersystemcassandra.service.OrderService
 */
@Repository
public interface OrderItemRepository extends CassandraRepository<OrderItem, UUID> {

    /**
     * Busca todos os itens de um pedido.
     *
     * CASSANDRA: Query PERFEITA - usa partition key diretamente.
     *
     * CQL: SELECT * FROM order_items WHERE order_id = ?
     *
     * PERFORMANCE: O(1) para localizar a partição + O(n) para ler n itens.
     * - Todos os itens do pedido estão na mesma partição (mesmo nó)
     * - Não requer ALLOW FILTERING
     * - Esta é a query mais eficiente possível em Cassandra!
     *
     * IMPORTANTE: A modelagem da tabela order_items foi projetada
     * especificamente para este caso de uso. Esta é a única query
     * necessária no contexto de um sistema de pedidos normal.
     *
     * EXEMPLO DE USO:
     * List<OrderItem> items = orderItemRepository.findByOrderId(orderId);
     * // Retorna todos os produtos deste pedido com preços, quantidades, etc.
     *
     * OBSERVAÇÃO: Os itens vêm ordenados por product_id (clustering key).
     * A ordem é determinística mas pode não ser a ordem que o usuário
     * adicionou os produtos (UUIDs são aleatórios).
     *
     * @param orderId ID do pedido
     * @return Lista de itens do pedido, ordenados por product_id
     */
    List<OrderItem> findByOrderId(UUID orderId);
}
