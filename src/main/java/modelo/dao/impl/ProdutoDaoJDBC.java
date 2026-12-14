package modelo.dao.impl;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import modelo.Categoria;
import modelo.Produto;
import modelo.dao.ProdutoDao;
import modelo.dao.db.DbException;

/**
 *
 * @author Lorenzo Bruscato
 */
public class ProdutoDaoJDBC implements ProdutoDao {

    private final Connection conn;

    public ProdutoDaoJDBC(Connection conn) {
        this.conn = conn;
    }

    @Override
    public void cadastrarProduto(Produto obj, Categoria cat) {
        String sql = "INSERT INTO produto "
                + "(nome, preco_unitario, unidade, quantidade_estoque, quantidade_minima, quantidade_maxima, categoria) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement st = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            st.setString(1, obj.getNome());
            st.setDouble(2, obj.getPreco());
            st.setString(3, obj.getUnidade());
            st.setInt(4, obj.getQuantidade());
            st.setInt(5, obj.getQuantidadeMinima());
            st.setInt(6, obj.getQuantidadeMaxima());
            st.setString(7, cat.getNome());

            int rowsAffected = st.executeUpdate();

            if (rowsAffected > 0) {

                try (ResultSet rs = st.getGeneratedKeys()) {

                    if (rs.next()) {
                        int id = rs.getInt(1);
                        obj.setId(id);
                    } else {
                        throw new DbException("Erro inesperado! Nenhuma chave foi gerada.");
                    }
                }
            }
        } catch (SQLException e) {
            throw new DbException(e.getMessage());
        }
    }

    @Override
    public void atualizarProduto(Produto obj) {
        String sql
                = "UPDATE produto SET "
                + "nome = ?, "
                + "preco_unitario = ?, "
                + "unidade = ?, "
                + "quantidade_estoque = ?, "
                + "quantidade_minima = ?, "
                + "quantidade_maxima = ?, "
                + "categoria = ? "
                + "WHERE id = ?";

        try (PreparedStatement st = conn.prepareStatement(sql)) {
            st.setString(1, obj.getNome());
            st.setDouble(2, obj.getPreco());
            st.setString(3, obj.getUnidade());
            st.setInt(4, obj.getQuantidade());
            st.setInt(5, obj.getQuantidadeMinima());
            st.setInt(6, obj.getQuantidadeMaxima());
            st.setString(7, obj.getCategoria().getNome());
            st.setInt(8, obj.getId());

            st.executeUpdate();

        } catch (SQLException e) {
            throw new DbException(e.getMessage());
        }
    }

    @Override
    public void atualizarProdutoCategoria(String nomeNovo, String nomeAntigo) {
        String sql = "UPDATE produto SET categoria = ? WHERE categoria = ?";
        try (PreparedStatement st = conn.prepareStatement(sql)) {
            st.setString(1, nomeNovo);
            st.setString(2, nomeAntigo);
            st.executeUpdate();
        } catch (SQLException e) {
            throw new DbException(e.getMessage());
        }
    }

    @Override
    public void deletarProdutoPorId(int objId) {
        Produto produto = procurarProdutoPorId(objId);
        if (produto == null) {
            throw new DbException("Produto não encontrado para exclusão.");
        }
        String sql = "DELETE FROM produto WHERE id = ?";
        try (PreparedStatement st = conn.prepareStatement(sql)) {
            st.setInt(1, objId);
            st.executeUpdate();
        } catch (SQLException e) {
            throw new DbException("Erro ao deletar produto: " + e.getMessage());
        }
    }

    @Override
    public List<Produto> buscarProdutosPorNomeCategoria(String nomeCategoria) {
        String sql = "SELECT * FROM produto WHERE categoria = ?";
        try (PreparedStatement st = conn.prepareStatement(sql)) {
            st.setString(1, nomeCategoria);
            try (ResultSet rs = st.executeQuery()) {
                List<Produto> list = new ArrayList<>();
                while (rs.next()) {
                    Produto p = instanciarProduto(rs); // Método que você já tem
                    list.add(p);
                }
                return list;
            }
        } catch (SQLException e) {
            throw new DbException(e.getMessage());
        }
    }

    @Override
    public void removerPorNomeCategoria(String nomeCategoria) {
        String sql = "DELETE FROM produto WHERE categoria = ?";
        try (PreparedStatement st = conn.prepareStatement(sql)) {
            st.setString(1, nomeCategoria);
            st.executeUpdate();
        } catch (SQLException e) {
            throw new DbException(e.getMessage());
        }
    }

    @Override
    public void aumentarTodosPrecos(double percentual) {
        String sql = "UPDATE produto SET preco_unitario = preco_unitario * (1 + ? / 100)";
        try (PreparedStatement st = conn.prepareStatement(sql)) {
            st.setDouble(1, percentual);
            st.executeUpdate();
        } catch (SQLException e) {
            throw new DbException(e.getMessage());
        }
    }

    @Override
    public void aumentarPrecoPorCategoria(double percentual, String categoria) {
        String sql = "UPDATE produto SET preco_unitario = preco_unitario * (1 + ? / 100) WHERE categoria = ?";
        try (PreparedStatement st = conn.prepareStatement(sql)) {
            st.setDouble(1, percentual);
            st.setString(2, categoria);
            st.executeUpdate();
        } catch (SQLException e) {
            throw new DbException(e.getMessage());
        }

    }

    @Override
    public void diminuirTodosPrecos(double percentual) {
        String sql = "UPDATE produto SET preco_unitario = preco_unitario * (1 - ? / 100)";
        try (PreparedStatement st = conn.prepareStatement(sql)) {
            st.setDouble(1, percentual);
            st.executeUpdate();
        } catch (SQLException e) {
            throw new DbException(e.getMessage());
        }
    }

    @Override
    public void diminuirPrecoPorCategoria(double percentual, String categoria) {
        String sql = "UPDATE produto SET preco_unitario = preco_unitario * (1 - ? / 100) WHERE categoria = ?";
        try (PreparedStatement st = conn.prepareStatement(sql)) {
            st.setDouble(1, percentual);
            st.setString(2, categoria);
            st.executeUpdate();
        } catch (SQLException e) {
            throw new DbException(e.getMessage());
        }
    }

    @Override
    public Produto procurarProdutoPorId(Integer id) {
        String sql = "SELECT * FROM produto WHERE id = ?";
        try (PreparedStatement st = conn.prepareStatement(sql)) {

            st.setInt(1, id);

            try (ResultSet rs = st.executeQuery()) {
                if (rs.next()) {
                    return instanciarProduto(rs);
                }
            }

        } catch (SQLException e) {
            throw new DbException(e.getMessage());
        }

        return null;
    }

    @Override
    public List<Produto> resgatarProdutos() {

        List<Produto> lista = new ArrayList<>();
        String sql = "SELECT * FROM produto";

        try (PreparedStatement st = conn.prepareStatement(sql)) {

            try (ResultSet rs = st.executeQuery()) {

                while (rs.next()) {
                    Produto obj = instanciarProduto(rs);
                    lista.add(obj);
                }
            }

        } catch (SQLException e) {
            throw new DbException(e.getMessage());
        }

        return lista;
    }

    private Produto instanciarProduto(ResultSet rs) throws SQLException {
        Produto prod = new Produto();
        prod.setId(rs.getInt("id"));
        prod.setNome(rs.getString("nome"));
        prod.setPreco(rs.getDouble("preco_unitario"));
        prod.setUnidade(rs.getString("unidade"));
        prod.setQuantidade(rs.getInt("quantidade_estoque"));
        prod.setQuantidadeMinima(rs.getInt("quantidade_minima"));
        prod.setQuantidadeMaxima(rs.getInt("quantidade_maxima"));

        Categoria cat = new Categoria();
        cat.setNome(rs.getString("categoria"));
        prod.setCategoria(cat);

        return prod;
    }

}
