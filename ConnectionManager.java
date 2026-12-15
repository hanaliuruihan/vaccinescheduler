package scheduler.db;

// allows java to read execute create.sql automatically
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Statement;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class ConnectionManager {

    //replaced azure connection settings, stores database locally
    private final String connectionUrl = "jdbc:sqlite:vaccinescheduler.db" +
            "?foreign_keys=on&date_class=TEXT&date_string_format=yyyy-MM-dd";
    private static boolean initialized;
    private Connection con = null;

    public Connection createConnection() {
        try {
            con = DriverManager.getConnection(connectionUrl);
            //auto table initialization
            if (!initialized) {
                try (Statement statement = con.createStatement()) {
                    for (String sql : Files.readString(Path.of("create.sql")).split(";")) {
                        if (!sql.isBlank()) statement.executeUpdate(sql);
                    }
                }
                initialized = true;
            }
        } catch (SQLException | IOException e) {
            throw new IllegalStateException("Could not open the scheduler database", e);
        }
        return con;
    }

    public void closeConnection() {
        try {
            this.con.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
