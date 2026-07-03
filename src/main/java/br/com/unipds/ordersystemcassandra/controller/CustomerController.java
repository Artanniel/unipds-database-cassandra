package br.com.unipds.ordersystemcassandra.controller;

import br.com.unipds.ordersystemcassandra.model.Customer;
import br.com.unipds.ordersystemcassandra.service.CustomerService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Controller REST para gerenciamento de clientes.
 *
 * Fornece endpoints HTTP para operações CRUD de clientes.
 * Camada de apresentação da API, delegando lógica de negócio para CustomerService.
 *
 * CONCEITOS SPRING REST DEMONSTRADOS:
 * - @RestController: Combina @Controller + @ResponseBody (retorna JSON automaticamente)
 * - @RequestMapping: Define prefixo base da URL (/api/customers)
 * - @GetMapping/@PostMapping/@PutMapping/@DeleteMapping: Verbos HTTP
 * - @PathVariable: Extrai parâmetro da URL
 * - @RequestBody: Converte JSON do request para objeto Java
 * - ResponseEntity: Controla status HTTP e corpo da resposta
 *
 * ENDPOINTS DISPONÍVEIS:
 * - POST   /api/customers           -> Criar cliente
 * - GET    /api/customers/{id}      -> Buscar cliente por ID
 * - GET    /api/customers/email/{email} -> Buscar cliente por email
 * - GET    /api/customers            -> Listar todos clientes
 * - GET    /api/customers/city/{city} -> Listar clientes por cidade
 * - GET    /api/customers/state/{state} -> Listar clientes por estado
 * - PUT    /api/customers/{id}       -> Atualizar cliente
 * - DELETE /api/customers/{id}       -> Deletar cliente
 *
 * CASSANDRA - CONSIDERAÇÕES DE PERFORMANCE:
 * - GET /{id}: Rápido (O(1)) - usa partition key
 * - GET /email/{email}: Lento (O(n)) - ALLOW FILTERING
 * - GET /city/{city}: Lento (O(n)) - ALLOW FILTERING
 * - GET /state/{state}: Lento (O(n)) - ALLOW FILTERING
 * - GET /: Lento (O(n)) - full table scan
 *
 * IMPORTANTE - TRATAMENTO DE ERROS:
 * Este controller usa tratamento básico de erros.
 * Em produção, implemente:
 * - @ControllerAdvice para tratamento global de exceções
 * - Validação com @Valid e Bean Validation
 * - Mensagens de erro padronizadas
 * - Logging de requisições
 *
 * @see br.com.unipds.ordersystemcassandra.model.Customer
 * @see br.com.unipds.ordersystemcassandra.service.CustomerService
 */
@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;

    /**
     * Construtor com injeção de dependência do CustomerService.
     *
     * @param customerService Service para lógica de negócio de clientes
     */
    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    /**
     * Cria um novo cliente.
     * POST /api/customers
     *
     * @param customer Objeto Customer no corpo da requisição (JSON)
     * @return 201 CREATED com o cliente criado (incluindo ID gerado)
     */
    @PostMapping
    public ResponseEntity<Customer> createCustomer(@RequestBody Customer customer) {
        Customer created = customerService.createCustomer(customer);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Busca um cliente por ID.
     * GET /api/customers/{id}
     *
     * CASSANDRA: Query rápida (O(1)) - busca direta pela partition key.
     *
     * @param id UUID do cliente
     * @return 200 OK com o cliente, ou 404 NOT FOUND se não existir
     */
    @GetMapping("/{id}")
    public ResponseEntity<Customer> getCustomerById(@PathVariable UUID id) {
        return customerService.getCustomerById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Busca um cliente por email.
     * GET /api/customers/email/{email}
     *
     * CASSANDRA: Query lenta (O(n)) - ALLOW FILTERING.
     * Use com moderação!
     *
     * DESABILITADO: Requer índice secundário ou tabela materializada.
     *
     * @param email Email do cliente
     * @return 200 OK com o cliente, ou 404 NOT FOUND se não existir
     */
    /*
    @GetMapping("/email/{email}")
    public ResponseEntity<Customer> getCustomerByEmail(@PathVariable String email) {
        return customerService.getCustomerByEmail(email)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
    */

    /**
     * Lista todos os clientes.
     * GET /api/customers
     *
     * CASSANDRA: Query lenta (O(n)) - full table scan.
     * Evite em produção com muitos dados. Implemente paginação.
     *
     * @return 200 OK com lista de clientes
     */
    @GetMapping
    public ResponseEntity<List<Customer>> getAllCustomers() {
        return ResponseEntity.ok(customerService.getAllCustomers());
    }

    /**
     * Lista clientes por cidade.
     * GET /api/customers/city/{city}
     *
     * CASSANDRA: Query lenta (O(n)) - ALLOW FILTERING.
     * DESABILITADO: Requer índice secundário ou tabela materializada.
     *
     * @param city Nome da cidade
     * @return 200 OK com lista de clientes da cidade
     */
    /*
    @GetMapping("/city/{city}")
    public ResponseEntity<List<Customer>> getCustomersByCity(@PathVariable String city) {
        return ResponseEntity.ok(customerService.getCustomersByCity(city));
    }
    */

    /**
     * Lista clientes por estado.
     * GET /api/customers/state/{state}
     *
     * CASSANDRA: Query lenta (O(n)) - ALLOW FILTERING.
     * DESABILITADO: Requer índice secundário ou tabela materializada.
     *
     * @param state Sigla ou nome do estado
     * @return 200 OK com lista de clientes do estado
     */
    /*
    @GetMapping("/state/{state}")
    public ResponseEntity<List<Customer>> getCustomersByState(@PathVariable String state) {
        return ResponseEntity.ok(customerService.getCustomersByState(state));
    }
    */

    /**
     * Atualiza um cliente existente.
     * PUT /api/customers/{id}
     *
     * @param id       UUID do cliente a atualizar
     * @param customer Novos dados do cliente (JSON)
     * @return 200 OK com cliente atualizado, ou 404 NOT FOUND se não existir
     */
    @PutMapping("/{id}")
    public ResponseEntity<Customer> updateCustomer(@PathVariable UUID id, @RequestBody Customer customer) {
        try {
            Customer updated = customerService.updateCustomer(id, customer);
            return ResponseEntity.ok(updated);
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Deleta um cliente.
     * DELETE /api/customers/{id}
     *
     * IMPORTANTE: Não verifica se cliente tem pedidos!
     * Em produção, adicione validação.
     *
     * @param id UUID do cliente a deletar
     * @return 204 NO CONTENT
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCustomer(@PathVariable UUID id) {
        customerService.deleteCustomer(id);
        return ResponseEntity.noContent().build();
    }
}
