package ma.emsi.studymind.db;

import ma.emsi.studymind.exception.DataAccessException;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;

/** Fabrique de connexions : une connexion par opération, pas de connexion partagée entre threads. */
public final class Database {
    private final String url;
    private final Path file;

    public Database(Path file) {
        this.file = file.toAbsolutePath();
        this.url = "jdbc:sqlite:" + this.file;
    }

    public Connection connect() throws SQLException {
        Connection connection = DriverManager.getConnection(url);
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
            st.execute("PRAGMA busy_timeout = 5000");
            return connection;
        } catch (SQLException ex) {
            connection.close();
            throw ex;
        }
    }

    public void initialize() throws DataAccessException {
        try {
            Files.createDirectories(file.getParent());
            Class.forName("org.sqlite.JDBC");
            try (InputStream stream = Database.class.getResourceAsStream("/schema.sql")) {
                if (stream == null) throw new IOException("schema.sql introuvable");
                String script = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                try (Connection con = connect(); Statement st = con.createStatement()) {
                    st.execute("PRAGMA journal_mode = WAL");
                    con.setAutoCommit(false);
                    try {
                        for (String sql : script.split(";")) {
                            if (!sql.isBlank()) st.execute(sql);
                        }
                        // Migration V1 : les anciennes données sans propriétaire sont
                        // conservées, puis attribuées au premier compte créé.
                        addOwnerColumn(con, "tasks");
                        addOwnerColumn(con, "study_sessions");
                        st.execute("CREATE INDEX IF NOT EXISTS idx_tasks_owner ON tasks(user_id,due_date)");
                        st.execute("CREATE INDEX IF NOT EXISTS idx_sessions_owner ON study_sessions(user_id,ended_at)");
                        con.commit();
                    } catch (SQLException ex) {
                        con.rollback();
                        throw ex;
                    }
                }
            }
        } catch (IOException | SQLException | ClassNotFoundException ex) {
            throw new DataAccessException("Impossible d'initialiser la base : " + file, ex);
        }
    }
    private void addOwnerColumn(Connection con, String table) throws SQLException {
        boolean exists = false;
        try (Statement st = con.createStatement(); ResultSet rs = st.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) if ("user_id".equals(rs.getString("name"))) exists = true;
        }
        if (!exists) {
            try (Statement st = con.createStatement()) {
                st.execute("ALTER TABLE " + table + " ADD COLUMN user_id INTEGER REFERENCES users(id)");
            }
        }
    }
    public Path getFile() { return file; }
}
