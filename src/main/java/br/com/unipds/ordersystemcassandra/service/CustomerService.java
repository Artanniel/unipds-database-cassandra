package br.com.unipds.ordersystemcassandra.service;

import br.com.unipds.ordersystemcassandra.model.Customer;
import br.com.unipds.ordersystemcassandra.repository.CustomerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Serviço de negócios para gerenciamento de clientes.
 *
 * Camada intermediária entre o controller e o repository, responsável por:
 * - Validação de regras de negócio
 * - Geração de IDs (UUIDs) para novos clientes
 * - Logging de operações
 * - Tratamento de erros
 *
 * CONCEITOS DEMONSTRADOS:
 * - Service Layer Pattern: Separação entre controller (API) e repository (dados)
 * - Dependency Injection: CustomerRepository injetado via construtor
 * - Logging com SLF4J: Rastreamento de operações para debugging e auditoria
 * - Optional Pattern: Métodos de busca retornam Optional para evitar NullPointerException
 *
 * CASSANDRA - CONSIDERAÇÕES:
 * - Sem transações ACID: Cada operação é atômica individualmente
 * - Geração de UUID: Feita na aplicação antes de salvar
 * - Update = Insert: save() funciona como upsert (insert ou update)
 * - Sem validação de unicidade: Email duplicado não é verificado pelo banco
 *
 * IMPORTANTE - LIMITAÇÕES DO CASSANDRA:
 * 1. Sem constraints: A aplicação deve validar emails duplicados
 * 2. Sem cascade: Deletar cliente não deleta pedidos automaticamente
 * 3. Queries lentas: findByCity/State/Email usam ALLOW FILTERING
 * 4. Eventual consistency: Em cluster, dados podem não aparecer imediatamente
 *
 * VALIDAÇÕES RECOMENDADAS (não implementadas aqui):
 * - Verificar email único antes de criar/atualizar
 * - Validar formato de email, telefone, CEP
 * - Verificar se cliente tem pedidos antes de deletar
 * - Sanitizar inputs para evitar injection
 *
 * @see br.com.unipds.ordersystemcassandra.model.Customer
 * @see br.com.unipds.ordersystemcassandra.repository.CustomerRepository
 * @see br.com.unipds.ordersystemcassandra.controller.CustomerController
 */
@Service
public class CustomerService {

    private static final Logger log = LoggerFactory.getLogger(CustomerService.class);

    private final CustomerRepository customerRepository;

    /**
     * Construtor com injeção de dependência.
     *
     * Spring injeta automaticamente o CustomerRepository.
     * Uso de injeção por construtor (recomendado) em vez de @Autowired em campos.
     *
     * @param customerRepository Repository para acesso aos dados de clientes
     */
    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    /**
     * Cria um novo cliente no sistema.
     *
     * Gera automaticamente um UUID se não fornecido e persiste no Cassandra.
     *
     * CASSANDRA:
     * - save() é um upsert: insere se não existe, atualiza se existe
     * - UUID gerado na aplicação (não no banco)
     * - Operação é atômica para este registro
     *
     * VALIDAÇÃO RECOMENDADA (não implementada):
     * - Verificar se email já existe: customerRepository.findByEmail(email)
     * - Validar formato de campos (email, telefone, CEP)
     *
     * @param customer Objeto Customer com dados do cliente
     * @return Customer persistido com ID gerado
     */
    public Customer createCustomer(Customer customer) {
        log.info("Creating customer: {}", customer.getName());
        if (customer.getId() == null) {
            customer.setId(UUID.randomUUID());
        }
        return customerRepository.save(customer);
    }

    /**
     * Busca um cliente por ID.
     *
     * CASSANDRA: Query eficiente (O(1)) - busca direta pela partition key.
     *
     * @param id UUID do cliente
     * @return Optional contendo o cliente se encontrado
     */
    public Optional<Customer> getCustomerById(UUID id) {
        log.info("Fetching customer by id: {}", id);
        return customerRepository.findById(id);
    }

    /**
     * Busca um cliente por email.
     *
     * CASSANDRA: Query lenta (O(n)) - usa ALLOW FILTERING (full table scan).
     * Use apenas ocasionalmente, não em alta frequência.
     *
     * @param email Email do cliente
     * @return Optional contendo o cliente se encontrado
     */
    public Optional<Customer> getCustomerByEmail(String email) {
        log.info("Fetching customer by email: {}", email);
        return customerRepository.findByEmail(email);
    }

    /**
     * Busca todos os clientes cadastrados.
     *
     * CASSANDRA: Query lenta (O(n)) - full table scan.
     * Evite usar com tabelas grandes. Considere paginação.
     *
     * @return Lista com todos os clientes
     */
    public List<Customer> getAllCustomers() {
        log.info("Fetching all customers");
        return customerRepository.findAll();
    }

    /**
     * Busca clientes de uma cidade específica.
     *
     * CASSANDRA: Query lenta (O(n)) - usa ALLOW FILTERING.
     * Apenas para relatórios ou datasets pequenos.
     *
     * @param city Nome da cidade
     * @return Lista de clientes da cidade
     */
    public List<Customer> getCustomersByCity(String city) {
        log.info("Fetching customers by city: {}", city);
        return customerRepository.findByCity(city);
    }

    /**
     * Busca clientes de um estado específico.
     *
     * CASSANDRA: Query lenta (O(n)) - usa ALLOW FILTERING.
     *
     * @param state Sigla ou nome do estado
     * @return Lista de clientes do estado
     */
    public List<Customer> getCustomersByState(String state) {
        log.info("Fetching customers by state: {}", state);
        return customerRepository.findByState(state);
    }

    /**
     * Atualiza os dados de um cliente existente.
     *
     * CASSANDRA: Busca o cliente (O(1)), depois salva (upsert).
     * Não há transação - se falhar após buscar, dados ficam inconsistentes.
     *
     * @param id              UUID do cliente a atualizar
     * @param customerDetails Novos dados do cliente
     * @return Cliente atualizado
     * @throws RuntimeException se cliente não for encontrado
     */
    public Customer updateCustomer(UUID id, Customer customerDetails) {
        log.info("Updating customer: {}", id);
        Optional<Customer> existingCustomer = customerRepository.findById(id);
        if (existingCustomer.isPresent()) {
            Customer customer = existingCustomer.get();
            customer.setName(customerDetails.getName());
            customer.setEmail(customerDetails.getEmail());
            customer.setPhone(customerDetails.getPhone());
            customer.setAddress(customerDetails.getAddress());
            customer.setCity(customerDetails.getCity());
            customer.setState(customerDetails.getState());
            customer.setZipCode(customerDetails.getZipCode());
            return customerRepository.save(customer);
        }
        throw new RuntimeException("Customer not found with id: " + id);
    }

    /**
     * Deleta um cliente do sistema.
     *
     * CASSANDRA: Cria tombstone (marcador de deleção), não remove fisicamente imediatamente.
     * Tombstones são removidas por compaction.
     *
     * IMPORTANTE: Não verifica se cliente tem pedidos! Em produção, adicione validação.
     *
     * @param id UUID do cliente a deletar
     */
    public void deleteCustomer(UUID id) {
        log.info("Deleting customer: {}", id);
        customerRepository.deleteById(id);
    }
}
