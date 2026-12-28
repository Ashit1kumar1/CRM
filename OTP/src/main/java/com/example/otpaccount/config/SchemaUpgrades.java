package com.example.otpaccount.config;

import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Widens columns that {@code ddl-auto: update} created narrower in older versions (it never alters existing
 * columns). Runs once Hibernate has updated the schema and before the app serves requests.
 */
@Component
public class SchemaUpgrades {

    private static final Logger log = LogManager.getLogger(SchemaUpgrades.class);

    /** Application numbers are up to 23 characters, e.g. MHPUDIPDCSE2027000001; prefixes up to 17. */
    private static final List<Widen> WIDEN = List.of(
            new Widen("customers", "account_number", 32),
            new Widen("application_sequences", "prefix", 24));

    private final JdbcTemplate jdbc;

    /** The EntityManagerFactory dependency makes this run after Hibernate's schema update. */
    public SchemaUpgrades(JdbcTemplate jdbc, EntityManagerFactory entityManagerFactory) {
        this.jdbc = jdbc;
    }

    @PostConstruct
    void upgrade() {
        for (Widen widen : WIDEN) {
            Integer length = jdbc.query("select character_maximum_length from information_schema.columns "
                            + "where upper(table_name) = upper(?) and upper(column_name) = upper(?)",
                    rs -> rs.next() ? (Integer) rs.getObject(1, Integer.class) : null, widen.table(), widen.column());
            if (length != null && length < widen.length()) {
                jdbc.execute("alter table " + widen.table() + " alter column " + widen.column()
                        + " set data type varchar(" + widen.length() + ")");
                log.info("Widened {}.{} from {} to {} characters", widen.table(), widen.column(), length,
                        widen.length());
            }
        }
    }

    private record Widen(String table, String column, int length) {
    }
}
