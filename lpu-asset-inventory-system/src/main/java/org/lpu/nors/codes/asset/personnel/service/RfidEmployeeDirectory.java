package org.lpu.nors.codes.asset.personnel.service;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import javax.sql.DataSource;
import org.lpu.nors.codes.asset.common.Texts;
import org.lpu.nors.codes.asset.config.GateAttendanceProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Reads employees from the RFID attendance database. Every statement is a SELECT,
 * and the pool itself is read-only. A failure here must not affect inventory reads.
 */
@Service
public class RfidEmployeeDirectory {

    static final String UNAVAILABLE =
            "Employee records are unavailable. Assignment cannot be completed right now.";

    private static final Logger log = LoggerFactory.getLogger(RfidEmployeeDirectory.class);
    private static final int LIMIT = 80;

    private static final String SEARCH = """
            SELECT id, employee_no, name, lpu_email, department, position
            FROM employees
            WHERE deleted = false
              AND (? = ''
                OR lower(name) LIKE ? ESCAPE '\\'
                OR lower(employee_no) LIKE ? ESCAPE '\\'
                OR lower(coalesce(rfid, '')) LIKE ? ESCAPE '\\'
                OR lower(coalesce(department, '')) LIKE ? ESCAPE '\\'
                OR lower(coalesce(position, '')) LIKE ? ESCAPE '\\')
            ORDER BY name
            LIMIT ?
            """;

    private static final String BY_NUMBER = """
            SELECT id, employee_no, name, lpu_email, department, position
            FROM employees
            WHERE deleted = false AND lower(employee_no) = lower(?)
            """;

    private final GateAttendanceProperties properties;
    private final JdbcTemplate jdbc;

    public RfidEmployeeDirectory(
            GateAttendanceProperties properties,
            @Qualifier("rfidDataSource") DataSource rfidDataSource
    ) {
        this.properties = properties;
        this.jdbc = new JdbcTemplate(rfidDataSource);
        this.jdbc.setQueryTimeout(8);
    }

    public List<RfidEmployee> search(String query) {
        requireConfigured();
        String term = like(query);
        try {
            return jdbc.query(SEARCH, (rs, row) -> map(rs), term, term, term, term, term, term, LIMIT);
        } catch (DataAccessException ex) {
            throw unavailable(ex);
        }
    }

    public RfidEmployee requireActive(String employeeNo) {
        requireConfigured();
        String number = Texts.trimToNull(employeeNo);
        if (number == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select an employee");
        }
        try {
            List<RfidEmployee> found = jdbc.query(BY_NUMBER, (rs, row) -> map(rs), number);
            if (found.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee record was not found");
            }
            return found.get(0);
        } catch (DataAccessException ex) {
            throw unavailable(ex);
        }
    }

    private void requireConfigured() {
        if (!properties.isConfigured()) {
            log.warn("RFID employee records are not configured");
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, UNAVAILABLE);
        }
    }

    private static ResponseStatusException unavailable(DataAccessException ex) {
        Throwable cause = ex.getMostSpecificCause();
        log.warn("RFID employee records could not be read: {}", cause.getMessage());
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, UNAVAILABLE);
    }

    private static RfidEmployee map(ResultSet rs) throws SQLException {
        return new RfidEmployee(
                rs.getLong("id"),
                rs.getString("employee_no"),
                rs.getString("name"),
                rs.getString("lpu_email"),
                rs.getString("department"),
                rs.getString("position")
        );
    }

    private static String like(String query) {
        String trimmed = Texts.trimToNull(query);
        if (trimmed == null) {
            return "";
        }
        String escaped = trimmed.toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    public record RfidEmployee(
            long sourceId,
            String employeeNo,
            String name,
            String lpuEmail,
            String department,
            String position
    ) {
    }
}
