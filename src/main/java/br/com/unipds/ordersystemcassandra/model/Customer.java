package br.com.unipds.ordersystemcassandra.model;

import org.springframework.data.cassandra.core.mapping.PrimaryKey;
import org.springframework.data.cassandra.core.mapping.Table;
import org.springframework.data.cassandra.core.mapping.Column;

import java.util.UUID;
import java.util.Objects;

/**
 * Entidade Cassandra que representa um cliente do sistema de pedidos.
 *
 * Mapeamento para a tabela 'customers' no banco de dados Cassandra.
 *
 * CONCEITOS CASSANDRA DEMONSTRADOS:
 * - @Table: Define o nome da tabela no keyspace do Cassandra
 * - @PrimaryKey: Define a chave primária (partition key simples)
 * - UUID como ID: Identificadores únicos universais, ideais para sistemas distribuídos
 * - Denormalização: Não usa relacionamentos (joins), dados duplicados são normais no Cassandra
 * - Schema simples: Cassandra é otimizado para leituras rápidas com chaves conhecidas
 *
 * DIFERENÇAS DO JPA/SQL:
 * - Sem @OneToMany: Cassandra não suporta joins, então não modelamos relacionamentos
 * - Sem @GeneratedValue: UUIDs são gerados na aplicação, não no banco
 * - Sem constraints: Cassandra não valida unique, foreign keys, etc
 * - Sem cascade: Operações em outras tabelas devem ser feitas manualmente
 *
 * PARTITION KEY:
 * - O ID é a partition key que determina em qual nó do cluster os dados ficam
 * - Buscas por ID são extremamente rápidas (O(1))
 * - Buscas por outros campos requerem índices secundários (mais lentos)
 *
 * @see br.com.unipds.ordersystemcassandra.repository.CustomerRepository
 * @see Order
 */
@Table("customers")
public class Customer {

    /**
     * Identificador único do cliente (chave primária).
     *
     * UUID (Universally Unique Identifier):
     * - Gerado pela aplicação usando UUID.randomUUID()
     * - Garante unicidade mesmo em sistemas distribuídos
     * - Não requer coordenação entre nós do cluster
     * - Versão 4 (random): 122 bits aleatórios
     *
     * CASSANDRA: Este UUID é a partition key, determinando em qual nó
     * do cluster Cassandra os dados deste cliente serão armazenados.
     */
    @PrimaryKey
    private UUID id;

    /**
     * Nome completo do cliente.
     */
    private String name;

    /**
     * Email do cliente.
     *
     * IMPORTANTE: Diferente de bancos SQL, Cassandra NÃO garante
     * unicidade automaticamente. A aplicação deve validar emails duplicados
     * ou criar um índice secundário (que tem custo de performance).
     */
    private String email;

    /**
     * Telefone de contato do cliente.
     */
    private String phone;

    /**
     * Endereço completo do cliente.
     */
    private String address;

    /**
     * Cidade do cliente.
     *
     * MODELAGEM CASSANDRA: Se precisar buscar clientes por cidade com frequência,
     * considere criar uma tabela separada 'customers_by_city' com partition key
     * composta (city, customer_id) - padrão de denormalização do Cassandra.
     */
    private String city;

    /**
     * Estado/UF do cliente.
     */
    private String state;

    /**
     * CEP do cliente.
     */
    @Column("zip_code")
    private String zipCode;

    /**
     * Construtor padrão necessário para o Spring Data Cassandra.
     * O framework usa este construtor para instanciar objetos ao mapear dados do Cassandra.
     */
    public Customer() {
    }

    /**
     * Construtor completo com todos os campos incluindo ID.
     *
     * Útil para reconstruir objetos a partir de dados já persistidos.
     *
     * @param id       ID único do cliente
     * @param name     Nome completo
     * @param email    Email de contato
     * @param phone    Telefone
     * @param address  Endereço completo
     * @param city     Cidade
     * @param state    Estado/UF
     * @param zipCode  CEP
     */
    public Customer(UUID id, String name, String email, String phone, String address, String city, String state, String zipCode) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.address = address;
        this.city = city;
        this.state = state;
        this.zipCode = zipCode;
    }

    /**
     * Construtor de conveniência para criar um novo cliente.
     *
     * Gera automaticamente um UUID para o novo cliente.
     *
     * @param name     Nome completo do cliente
     * @param email    Email de contato
     * @param phone    Telefone
     * @param address  Endereço completo
     * @param city     Cidade
     * @param state    Estado/UF
     * @param zipCode  CEP
     */
    public Customer(String name, String email, String phone, String address, String city, String state, String zipCode) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.address = address;
        this.city = city;
        this.state = state;
        this.zipCode = zipCode;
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

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getZipCode() {
        return zipCode;
    }

    public void setZipCode(String zipCode) {
        this.zipCode = zipCode;
    }

    /**
     * Compara dois clientes com base em todos os campos.
     *
     * @param o Objeto a ser comparado
     * @return true se os clientes são iguais em todos os campos
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Customer customer = (Customer) o;
        return Objects.equals(id, customer.id) &&
               Objects.equals(name, customer.name) &&
               Objects.equals(email, customer.email) &&
               Objects.equals(phone, customer.phone) &&
               Objects.equals(address, customer.address) &&
               Objects.equals(city, customer.city) &&
               Objects.equals(state, customer.state) &&
               Objects.equals(zipCode, customer.zipCode);
    }

    /**
     * Gera o hash code baseado em todos os campos.
     * Deve ser consistente com equals().
     *
     * @return hash code do cliente
     */
    @Override
    public int hashCode() {
        return Objects.hash(id, name, email, phone, address, city, state, zipCode);
    }

    /**
     * Representação em String do cliente com todos os campos.
     *
     * @return String formatada com os dados do cliente
     */
    @Override
    public String toString() {
        return "Customer{" +
                "id=" + id +
                ", name='" + name + '\'' +
                ", email='" + email + '\'' +
                ", phone='" + phone + '\'' +
                ", address='" + address + '\'' +
                ", city='" + city + '\'' +
                ", state='" + state + '\'' +
                ", zipCode='" + zipCode + '\'' +
                '}';
    }
}
