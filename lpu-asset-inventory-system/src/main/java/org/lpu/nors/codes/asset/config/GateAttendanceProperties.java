package org.lpu.nors.codes.asset.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Read-only connection to the RFID attendance Postgres (employees).
 * This application never writes to that database.
 */
@ConfigurationProperties(prefix = "app.gate-attendance")
public class GateAttendanceProperties {

    private String dbHost = "";
    private int dbPort = 5432;
    private String dbName = "postgres";
    private String dbUsername = "postgres";
    private String dbPassword = "";

    public boolean isConfigured() {
        return dbHost != null && !dbHost.isBlank();
    }

    public String jdbcUrl() {
        return "jdbc:postgresql://" + dbHost.trim() + ":" + dbPort + "/" + dbName
                + "?connectTimeout=4&socketTimeout=8&ApplicationName=lpu-asset-inventory";
    }

    public String getDbHost() {
        return dbHost;
    }

    public void setDbHost(String dbHost) {
        this.dbHost = dbHost;
    }

    public int getDbPort() {
        return dbPort;
    }

    public void setDbPort(int dbPort) {
        this.dbPort = dbPort;
    }

    public String getDbName() {
        return dbName;
    }

    public void setDbName(String dbName) {
        this.dbName = dbName;
    }

    public String getDbUsername() {
        return dbUsername;
    }

    public void setDbUsername(String dbUsername) {
        this.dbUsername = dbUsername;
    }

    public String getDbPassword() {
        return dbPassword;
    }

    public void setDbPassword(String dbPassword) {
        this.dbPassword = dbPassword;
    }
}
