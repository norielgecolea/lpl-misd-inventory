package org.lpu.nors.codes.asset.config;

import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.boot.autoconfigure.flyway.FlywayDataSource;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Primary datasource is this system's inventory database.
 * The RFID datasource is a separate read-only pool and is not used by Flyway or JPA.
 */
@Configuration
public class RfidDataSourceConfig {

    @Bean
    @Primary
    @ConfigurationProperties("spring.datasource")
    public DataSourceProperties inventoryDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean
    @Primary
    @FlywayDataSource
    @ConfigurationProperties("spring.datasource.hikari")
    public DataSource dataSource(DataSourceProperties inventoryDataSourceProperties) {
        HikariDataSource dataSource = inventoryDataSourceProperties
                .initializeDataSourceBuilder()
                .type(HikariDataSource.class)
                .build();
        dataSource.setPoolName("asset-db");
        return dataSource;
    }

    @Bean
    @Primary
    public JdbcTemplate jdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean(name = "rfidDataSource")
    public DataSource rfidDataSource(GateAttendanceProperties gate) {
        HikariDataSource dataSource = new HikariDataSource();
        if (gate.isConfigured()) {
            dataSource.setJdbcUrl(gate.jdbcUrl());
            dataSource.setUsername(gate.getDbUsername());
            dataSource.setPassword(gate.getDbPassword());
        } else {
            dataSource.setJdbcUrl("jdbc:postgresql://127.0.0.1:1/postgres");
            dataSource.setUsername("postgres");
            dataSource.setPassword("");
        }
        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setPoolName("rfid-db");
        dataSource.setMaximumPoolSize(2);
        dataSource.setMinimumIdle(0);
        dataSource.setReadOnly(true);
        dataSource.setConnectionInitSql("SET default_transaction_read_only = on");
        dataSource.setInitializationFailTimeout(-1);
        dataSource.setConnectionTimeout(4_000);
        dataSource.setValidationTimeout(2_000);
        return dataSource;
    }
}
