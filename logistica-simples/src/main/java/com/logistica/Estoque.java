import java.sql.Connection;

public class Estoque {
    private final Connection con;

    public Estoque(Connection con) {
        this.con = con;
    }

    public void cadastrarProduto(String sku, String nome, int minimo) {
        if (sku.isBlank() || nome.isBlank()) {
            throw new IllegalArgumentException("SKU e nome são obrigatórios");
        if (minimo < 0) {
            throw new IllegalArgumentException("Mínimo não pode ser negativo");
        }
        String sql = "INSERT INTO produto(sku, nome, minimo) VALUES (?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, sku);
            ps.setString(2, nome);
            ps.setInt(3, minimo);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Não foi possível cadastrar o produto", e);
        }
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
}
