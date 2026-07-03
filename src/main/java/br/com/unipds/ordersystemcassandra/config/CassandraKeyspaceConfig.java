package br.com.unipds.ordersystemcassandra.config;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.CqlSessionBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;
import java.net.InetSocketAddress;

/**
 * Configuração para criar automaticamente o keyspace do Cassandra na inicialização.
 *
 * Esta classe garante que o keyspace seja criado antes da aplicação tentar se conectar,
 * eliminando a necessidade de executar scripts CQL manualmente.
 */
@Configuration
public class CassandraKeyspaceConfig {

    private static final Logger logger = LoggerFactory.getLogger(CassandraKeyspaceConfig.class);

    @Value("${spring.cassandra.keyspace-name}")
    private String keyspaceName;

    @Value("${spring.cassandra.contact-points}")
    private String contactPoints;

    @Value("${spring.cassandra.port}")
    private int port;

    @Value("${spring.cassandra.local-datacenter}")
    private String localDatacenter;

    /**
     * Cria o keyspace automaticamente se não existir.
     * Executado antes da inicialização completa do Spring Data Cassandra.
     */
    @PostConstruct
    public void createKeyspaceIfNotExists() {
        logger.info("Verificando existência do keyspace '{}'...", keyspaceName);

        try (CqlSession session = new CqlSessionBuilder()
                .addContactPoint(new InetSocketAddress(contactPoints, port))
                .withLocalDatacenter(localDatacenter)
                .build()) {

            String createKeyspaceCql = String.format(
                "CREATE KEYSPACE IF NOT EXISTS %s " +
                "WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1}",
                keyspaceName
            );

            session.execute(createKeyspaceCql);
            logger.info("Keyspace '{}' criado ou já existe.", keyspaceName);

        } catch (Exception e) {
            logger.error("Erro ao criar keyspace '{}': {}", keyspaceName, e.getMessage());
            throw new RuntimeException("Falha ao inicializar keyspace do Cassandra", e);
        }
    }
}