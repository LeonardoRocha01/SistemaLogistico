package com.logistica;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Estoque {

    public record Linha(String sku, String nome, int qtd, int minimo) {}
    public record LoteInfo(String codigo, String validade, int qtd, String local) {}
    public record Retirada (String lote, String local, int qtd) {}
    public record LoteRow(long id, String codigo, String local, int qtd) {}

    @FunctionalInterface
    private interface Operacao<T> {
        T executar() throws SQLException;
    }

    private final Connection con;

    public Estoque(Connection con) {
        this.con = con;
    }

    private <T> T transacao(Operacao<T> op) {
        try {
           if (!con.getAutoCommit()) {
                return op.executar();
            }
            con.setAutoCommit(false);
            try{
            T resultado = op.executar();
            con.commit();
            return resultado;
        } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            } finally {
              con.setAutoCommit(true);
            }
            }catch (SQLException e) {
            throw new RuntimeException("Erro ao executar a operação." + e.getMessage(), e);
        }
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

    /** Registra a entrada de um lote. Se o lote já existe no mesmo local, soma a quantidade. */
    public void entrada(String sku, String lote, LocalDate validade, int qtd, String local, String origem){
        if (qtd <= 0)
            throw new IllegalArgumentException("A quantidade deve ser positiva.");
        if (lote.isBlank() || local.isBlank())
            throw new IllegalArgumentException("Lote e local são obrigatórios.");
        if (!existeProduto(sku))
            throw new IllegalArgumentException("Produto não cadastrado: " + sku);

        String upsert = "INSERT INTO lote(sku, codigo, validade, qtd, local) VALUES(?, ?, ?, ?, ?) " +
                "ON CONFLICT(sku, codigo, local) DO UPDATE SET qtd = qtd + excluded.qtd";

        transacao(() -> {

           try (PreparedStatement ps = con.prepareStatement(upsert)) {
                ps.setString(1, sku);
                ps.setString(2, lote);
                ps.setString(3, validade == null ? null : validade.toString());
                ps.setInt(4, qtd);
                ps.setString(5, local);
                ps.executeUpdate();
            }
            registrarMov("ENTRADA", sku, lote, qtd, origem);
            return null;
        });
    }

/** Saída pela regra FEFO: consome primeiro o lote que vence antes. */
    public List<Retirada> saida(String sku, int qtd, String origem) {
        if (qtd <= 0)
            throw new IllegalArgumentException("A quantidade deve ser positiva.");
        if (!existeProduto(sku))
            throw new IllegalArgumentException("Produto não cadastrado: " + sku);

        return transacao(() -> {
            int disponivel = saldo(sku);
            if (disponivel < qtd)
                throw new IllegalStateException("Estoque insuficiente: " + disponivel + " < " + qtd);
        

         // 1) lê os lotes do que vence primeiro para o que vence depois
        List<LoteRow> lotes = new ArrayList<>();
        String sql = "SELECT id, codigo, local, qtd FROM lote " + "WHERE sku = ? AND qtd > 0 ORDER BY validade IS NULL, validade, id";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, sku);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lotes.add(new LoteRow(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getInt(4)));
                }
            }
}

        List<Retirada> retiradas = new ArrayList<>();
       int falta = qtd;
       for (LoteRow lote : lotes) {
            if (falta == 0)
                break;
            int tirar = Math.min(falta, lote.qtd);

            try (PreparedStatement ps = con.prepareStatement("UPDATE lote SET qtd = qtd - ? WHERE id = ?")) {
                ps.setInt(1, tirar);
                ps.setLong(2, lote.id);
                ps.executeUpdate();
            }
            registrarMov("SAIDA", sku, lote.codigo(), tirar, origem);
            retiradas.add(new Retirada(lote.codigo, lote.local, tirar));
            falta -= tirar;
        }
        return retiradas;
    });
} 

public int saldo(String sku) {
        String sql = "SELECT COALESCE(SUM(qtd), 0) FROM lote WHERE sku = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, sku);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao consultar o saldo.", e);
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

    public List<String> ultimasMovimentacoes( int limite) {
        List<String> linhas = new ArrayList<>();
        String sql = "SELECT data, tipo, lote, qtd, origem FROM mov ORDER BY id DESC LIMIT ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, limite);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                   linhas.add(String.format("%s  %-8s %-10s lote %-6s qtd %-5d %s",
                            rs.getString(1), rs.getString(2), rs.getString(3),
                            rs.getString(4), rs.getInt(5), rs.getString(6)));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao consultar movimentações: " + e.getMessage(), e);
        }
        return linhas;
    }


    private void registrarMov(String tipo, String sku, String lote, int qtd, String origem) throws SQLException {
        String sql = "INSERT INTO mov(data, tipo, sku, lote, qtd, origem) VALUES(?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, LocalDateTime.now().withNano(0).toString());
            ps.setString(2, tipo);
            ps.setString(3, sku);
            ps.setString(4, lote);
            ps.setInt(5, qtd);
            ps.setString(6, origem);
            ps.executeUpdate();
        }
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