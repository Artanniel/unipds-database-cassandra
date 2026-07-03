package br.com.unipds.ordersystemcassandra.repository;

import br.com.unipds.ordersystemcassandra.model.Customer;
import org.springframework.data.cassandra.repository.CassandraRepository;
import org.springframework.data.cassandra.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repositório Spring Data Cassandra para a entidade Customer.
 *
 * Fornece operações CRUD e queries customizadas para clientes.
 *
 * CONCEITOS SPRING DATA CASSANDRA DEMONSTRADOS:
 * - CassandraRepository: Interface base com métodos CRUD (save, findById, findAll, delete, etc)
 * - Query Methods: Métodos derivados do nome (findByEmail, findByCity, findByState)
 * - @Query: Queries CQL customizadas com ALLOW FILTERING
 * - ALLOW FILTERING: Necessário para queries sem partition key
 *
 * DIFERENÇAS DO JPA/SQL:
 * - Sem @Transactional: Cassandra não tem transações multi-statement
 * - ALLOW FILTERING: Required para queries que não usam partition key (mais lentas)
 * - Sem joins: Métodos retornam apenas dados da tabela customers
 * - Sem pagination eficiente: Cassandra não suporta OFFSET, use token-based pagination
 *
 * PERFORMANCE DE QUERIES:
 * - findById(UUID): O(1) - Busca direta pela partition key (RÁPIDO)
 * - findByEmail/City/State: O(n) - Full table scan com ALLOW FILTERING (LENTO)
 * - findAll(): O(n) - Full table scan (LENTO em tabelas grandes)
 *
 * MODELAGEM RECOMENDADA:
 * Para queries frequentes por email/city/state, considere:
 * - Criar índice secundário (tem custo de escrita)
 * - Criar tabelas denormalizadas (customers_by_email, customers_by_city)
 * - Usar Materialized Views (se disponível na versão do Cassandra)
 *
 * IMPORTANTE: ALLOW FILTERING deve ser evitado em produção para tabelas grandes.
 * Use apenas para queries administrativas ou em desenvolvimento.
 *
 * @see br.com.unipds.ordersystemcassandra.model.Customer
 * @see br.com.unipds.ordersystemcassandra.service.CustomerService
 */
@Repository
public interface CustomerRepository extends CassandraRepository<Customer, UUID> {

    /**
     * Busca um cliente por email.
     *
     * CASSANDRA: Esta query usa ALLOW FILTERING implicitamente (Spring Data adiciona).
     * Email não é partition key, então é uma query lenta (full table scan).
     *
     * PERFORMANCE: O(n) - percorre todos os registros da tabela.
     *
     * ALTERNATIVA EFICIENTE: Criar tabela denormalizada 'customers_by_email'
     * com partition key (email).
     *
     * @param email Email do cliente
     * @return Optional contendo o cliente se encontrado
     */
    Optional<Customer> findByEmail(String email);

    /**
     * Busca todos os clientes de uma cidade.
     *
     * CASSANDRA: Query com ALLOW FILTERING (full table scan).
     * City não é partition key, então percorre toda a tabela.
     *
     * PERFORMANCE: O(n) - lento em tabelas grandes.
     *
     * USO RECOMENDADO: Apenas para relatórios administrativos ou datasets pequenos.
     *
     * @param city Nome da cidade
     * @return Lista de clientes da cidade especificada
     */
    List<Customer> findByCity(String city);

    /**
     * Busca todos os clientes de um estado.
     *
     * CASSANDRA: Query com ALLOW FILTERING (full table scan).
     * State não é partition key.
     *
     * PERFORMANCE: O(n) - lento em tabelas grandes.
     *
     * MODELAGEM ALTERNATIVA: Criar tabela 'customers_by_state' com
     * partition key (state, customer_id) para queries eficientes.
     *
     * @param state Sigla ou nome do estado
     * @return Lista de clientes do estado especificado
     */
    List<Customer> findByState(String state);

    /**
     * Busca um cliente por email usando query CQL explícita.
     *
     * CASSANDRA: Demonstra uso de @Query com CQL nativo e ALLOW FILTERING explícito.
     * Funcionalmente idêntico ao findByEmail(), mas mostra controle direto da query.
     *
     * CQL: SELECT * FROM customers WHERE email = ? ALLOW FILTERING
     * - SELECT *: retorna todas as colunas
     * - WHERE email = ?0: ?0 é substituído pelo primeiro parâmetro
     * - ALLOW FILTERING: permite query sem partition key (obrigatório aqui)
     *
     * PERFORMANCE: O(n) - full table scan, mesmo problema que findByEmail().
     *
     * @param email Email do cliente
     * @return Optional contendo o cliente se encontrado
     */
    @Query("SELECT * FROM customers WHERE email = ?0 ALLOW FILTERING")
    Optional<Customer> findCustomerByEmail(String email);
}
