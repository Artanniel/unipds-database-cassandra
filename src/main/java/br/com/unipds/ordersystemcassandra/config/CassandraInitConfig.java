package br.com.unipds.ordersystemcassandra.config;

import com.datastax.oss.driver.api.core.CqlSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.cassandra.CqlSessionBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.data.cassandra.core.cql.session.init.ResourceKeyspacePopulator;

import java.net.InetSocketAddress;
import java.time.Duration;
import com.datastax.oss.driver.api.core.config.DriverConfigLoader;
import com.datastax.oss.driver.api.core.config.DefaultDriverOption;

@Configuration
public class CassandraInitConfig {

    private static final Logger log = LoggerFactory.getLogger(CassandraInitConfig.class);

    @Value("file:init-scripts/01-schema.cql")
    private Resource schemaScript;

    @Value("file:init-scripts/02-sample-data.cql")
    private Resource dataScript;

    @Value("${spring.cassandra.contact-points:localhost}")
    private String contactPoints;

    @Value("${spring.cassandra.port:9042}")
    private int port;

    @Value("${spring.cassandra.local-datacenter:datacenter1}")
    private String localDatacenter;

    /**
     * Este customizador é executado ANTES do Spring Boot instanciar o CqlSession oficial
     * da aplicação (que exige que a keyspace 'ordersystem' já exista).
     * 
     * Aqui criamos uma sessão temporária genérica (sem especificar keyspace) para 
     * poder executar os scripts de criação do schema e a carga inicial dos dados.
     */
    @Bean
    public CqlSessionBuilderCustomizer cqlSessionBuilderCustomizer() {
        return builder -> {
            log.info("Iniciando execução dos scripts de inicialização do Cassandra...");
            
            DriverConfigLoader loader = DriverConfigLoader.programmaticBuilder()
                    .withDuration(DefaultDriverOption.REQUEST_TIMEOUT, Duration.ofSeconds(10))
                    .build();

            try (CqlSession tempSession = CqlSession.builder()
                    .addContactPoint(new InetSocketAddress(contactPoints, port))
                    .withLocalDatacenter(localDatacenter)
                    .withConfigLoader(loader)
                    .build()) {
                
                ResourceKeyspacePopulator populator = new ResourceKeyspacePopulator();
                populator.addScript(schemaScript);
                populator.addScript(dataScript);
                
                populator.populate(tempSession);
                log.info("Scripts de inicialização executados com sucesso.");
                
            } catch (Exception e) {
                log.error("Erro ao executar os scripts de inicialização do Cassandra.", e);
            }
        };
    }
}
