package com.logistica;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public final class Db {
    private Db() {}

    public static Connection open() throws SQLException {
        Connection c = DriverManager.getConnection("jdbc:sqlite:logistica.db");
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA foreign_keys=ON");
        }
        return c;
    }

    public static void init(Connection c) throws SQLException {
        try (Statement s = c.createStatement()) {
            s.execute("""
                CREATE TABLE IF NOT EXISTS produto(
                    sku    TEXT PRIMARY KEY,
                    nome   TEXT NOT NULL,
                    minimo INTEGER NOT NULL DEFAULT 5
                )""");

            s.execute("""
                CREATE TABLE IF NOT EXISTS lote(
                    id    INTEGER PRIMARY KEY AUTOINCREMENT,
                    sku   TEXT NOT NULL REFERENCES produto(sku),
                    codigo TEXT NOT NULL,
                    validade TEXT,
                    qtd INTEGER NOT NULL CHECK (qtd >= 0),
                    local TEXT NOT NULL,
                    UNIQUE(sku, codigo, local)
                )""");

            s.execute("""
                CREATE TABLE IF NOT EXISTS mov(
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    data TEXT NOT NULL,
                    tipo TEXT NOT NULL,
                    sku TEXT NOT NULL,
                    lote TEXT, 
                    qtd INTEGER NOT NULL,
                    origem TEXT,
                )""");
        }
    }
}