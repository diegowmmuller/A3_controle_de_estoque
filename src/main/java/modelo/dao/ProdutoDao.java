package modelo.dao;

import java.util.List;
import modelo.Categoria;
import modelo.Produto;

public interface ProdutoDao {

    Produto procurarProdutoPorId(Integer id);

    void cadastrarProduto(Produto obj, Categoria cat);

    void atualizarProduto(Produto obj);

    void atualizarProdutoCategoria(String nomeNovo, String nomeAntigo);

    void deletarProdutoPorId(int objId);

    List<Produto> resgatarProdutos();

    List<Produto> buscarProdutosPorNomeCategoria(String nomeCategoria);

    void removerPorNomeCategoria(String nomeCategoria);

    void aumentarTodosPrecos(double percentual);

    void aumentarPrecoPorCategoria(double percentual, String categoria);

    void diminuirTodosPrecos(double percentual);

    void diminuirPrecoPorCategoria(double percentual, String categoria);
}