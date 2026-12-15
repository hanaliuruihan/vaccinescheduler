package scheduler.db;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;
public class ConnectionManager {
    private final String url;

    public ConnectionManager(Path file) throws SQLException, IOException {
        url = "jdbc:sqlite:" + file.toAbsolutePath().normalize().toUri()
                + "?foreign_keys=on&busy_timeout=5000&transaction_mode=IMMEDIATE";
        String schema;
        try (var stream = ConnectionManager.class.getResourceAsStream("/create.sql")) {
            if (stream == null) throw new IOException("Missing create.sql on classpath");
            schema = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        try (var con = open(); var statement = con.createStatement()) {
            for (String sql : schema.split(";")) {
                if (!sql.isBlank()) statement.executeUpdate(sql);
            }
        }
    }

    public Connection open() throws SQLException {
        return DriverManager.getConnection(url);
    }

    private static PreparedStatement prepare(Connection con, String sql, Object[] args) throws SQLException {
        var statement = con.prepareStatement(sql);
        for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
        return statement;
    }

    public static int update(Connection con, String sql, Object... args) throws SQLException {
        try (var statement = prepare(con, sql, args)) {
            return statement.executeUpdate();
        }
    }

    public interface Mapper<T> {
        T read(ResultSet row) throws SQLException;
    }

    public static <T> List<T> query(Connection con, String sql, Mapper<T> mapper, Object... args) throws SQLException {
        try (var statement = prepare(con, sql, args); var rows = statement.executeQuery()) {
            List<T> result = new ArrayList<>();
            while (rows.next()) result.add(mapper.read(rows));
            return result;
        }
    }
}
