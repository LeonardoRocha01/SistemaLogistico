package com.logistica;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class Estoque {

    public record Linha(String sku, String nome, int qtd, int minimo) {}
    public record LoteInfo(String codigo, String validade, int qtd, String local) {}

    private final Connection con;

    public Estoque(Connection con) {
        this.con = con;
    }

    public void cadastrarProduto(String sku, String nome, int minimo) {
        if (sku.isBlank() || nome.isBlank())
            throw new IllegalArgumentException("SKU e nome são obrigatórios.");
        if (minimo < 0)
            throw new IllegalArgumentException("O estoque mínimo não pode ser negativo.");

        String sql = "INSERT INTO produto(sku, nome, minimo) VALUES(?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, sku);
            ps.setString(2, nome);
            ps.setInt(3, minimo);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Não foi possível cadastrar (o SKU já existe?).", e);
        }
    }
    public void entrada(String sku, String lote, LocalDate validade, int qtd, String local, String origem){
        if (qtd <= 0)
            throw new IllegalArgumentException("A quantidade deve ser positiva.");
        if (lote.isBlank() || local.isBlank())
            throw new IllegalArgumentException("Lote e local são obrigatórios.");
        if (!exiteProduto(sku))
            throw new IllegalArgumentException("Produto não cadastrado: " + sku);

        String upsert = "INSERT INTO lote(sku, codigo, validade, qtd, local) VALUES(?, ?, ?, ?, ?) " +
                "ON CONFLICT(sku, codigo, local) DO UPDATE SET qtd = qtd + excluded.qtd";

        String log = "INSERT INTO mov(data, tipo, sku, lote, qtd, origem) VALUES(?, ?, ?, ?, ?, ?)";
        
        try {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(upsert)) {
                ps.setString(1, sku);
                ps.setString(2, lote);
                ps.setString(3, validade == null ? null : validade.toString());
                ps.setInt(4, qtd);
                ps.setString(5, local);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = con.prepareStatement(log)) {
                ps.setObject(1, LocalDate.now().withNano(0).toString());
                ps.setString(2, sku);
                ps.setString(3, sku);
                ps.setString(4, lote);
                ps.setInt(5, qtd);
                ps.setString(6, origem);
                ps.executeUpdate();
            }
            con.commit();
        } catch (SQLException e) {
            con.rollback();
            throw new RuntimeException("Não foi possível registrar a entrada.", e);
        } finally {
            con.setAutoCommit(true);
        }
    }


    public List<Produto> listarProdutos() {
        List<Produto> lista = new ArrayList<>();
        String sql = "SELECT sku, nome, minimo FROM produto ORDER BY sku";
        try (Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                lista.add(new Produto(rs.getString("sku"), rs.getString("nome"), rs.getInt("minimo")));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao listar produtos.", e);
        }
        return lista;
    }

    public List<Linha> listarEstoque() {
        List<Linha> lista = new ArrayList<>();
        String sql = "SELECT p.sku, p.nome, COALESCE(SUM(l.qtd), 0),  p.minimo "
            + "FROM produto p LEFT JOIN lote l ON l.sku =  p.sku "
            + "GROUP BY p.sku ORDER BY p.sku ";
        
        try (Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                lista.add(new Linha(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getInt(4)));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao consultar estoque.", e);
        }
        return lista;
    }
     public List<LoteInfo> listarLotes(String sku) {
        List<LoteInfo> lista = new ArrayList<>();
        String sql = "SELECT codigo, validade, qtd, local FROM lote "
                   + "WHERE sku = ? AND qtd > 0 ORDER BY validade IS NULL, validade, id";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, sku);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(new LoteInfo(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getString(4)));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao consultar os lotes.", e);
        }
        return lista;
    }

    private boolean existeProduto(String sku) {
        try (PreparedStatement ps = con.prepareStatement("SELECT 1 FROM produto WHERE sku = ?")) {
            ps.setString(1, sku);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao verificar o produto.", e);
        }
    }
}