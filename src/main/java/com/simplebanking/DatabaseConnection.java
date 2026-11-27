package com.simplebanking;

import java.io.FileReader;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/** Opens a connection only when requested; it never creates or changes tables. */
public class DatabaseConnection {
    public static Connection getConnection() throws IOException, SQLException {
        return getConnection(loadSettings());
    }

    // The test and connection method read the same file with the same property names.
    static Properties loadSettings() throws IOException {
        Properties settings = new Properties();

        // This local file stays outside source code and outside the built JAR.
        try (FileReader file = new FileReader("config/database.properties", StandardCharsets.UTF_8)) {
            settings.load(file);
        }

        String url = settings.getProperty("db.url");
        String user = settings.getProperty("db.user");
        String password = settings.getProperty("db.password");
        if (url == null || user == null || user.trim().isEmpty() || password == null) {
            throw new IOException("Set db.url, db.user and db.password in config/database.properties.");
        }
        // Restrict this project to its own local database.
        if (!url.matches("jdbc:mysql://(localhost|127\\.0\\.0\\.1):[0-9]+/simple_banking_db(\\?.*)?")) {
            throw new IOException("Use a local JDBC URL for simple_banking_db only.");
        }
        if (user.equals("YOUR_DATABASE_USER") || password.equals("YOUR_DATABASE_PASSWORD")) {
            throw new IOException("Replace the example credentials with your actual database credentials.");
        }

        return settings;
    }

    // Method overloading: the test can connect using the settings it just checked.
    static Connection getConnection(Properties settings) throws SQLException {
        String url = settings.getProperty("db.url");
        String user = settings.getProperty("db.user");
        String password = settings.getProperty("db.password");
        // JDBC loads the MySQL driver supplied by Maven automatically.
        // The caller must close the returned Connection after using it.
        return DriverManager.getConnection(url, user, password);
    }
}
