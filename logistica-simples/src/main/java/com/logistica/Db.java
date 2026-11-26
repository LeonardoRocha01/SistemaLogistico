import java.beans.Statement;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class Db {

    private Db(){}
    
    public static Connection open() throws SQLException{
        Connection c = DriverManager.getConnection("jdbc:sqlite:logistica.db");

        try(Statement s = c.createStatement()){
            s.execute("PRAGMA foreign_keys=ON");
        }
        return c;
    }
    public static void init(Connection c) throws SQLException{
        try(Statement s = c.createStatement()) {
            s.execute("""
                CREATE TABLE IF NOT EXIST produto(
                    sku TEXT PRIMARY KEY,
                    nome TEXT NOT NULL,
                    minimo INTEGER NOT NULL DEFAULT 5)""");
        }
    }
}
