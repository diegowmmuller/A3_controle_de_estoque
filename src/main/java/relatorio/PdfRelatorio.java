package relatorio;

import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import modelo.dao.db.DbException;

public class PdfRelatorio {

    private final Connection conn;

    public PdfRelatorio(Connection conn) {
        this.conn = conn;
    }

    @FunctionalInterface
    private interface ConverterLinha {
        String[] converter(ResultSet rs) throws SQLException;
    }

    private void gerarRelatorio(
            String caminho,
            String nomeArquivo,
            String titulo,
            String sql,
            String[] colunas,
            float[] posicoes,
            ConverterLinha converterLinha,
            boolean totalEstoque) {

        File arquivo = prepararArquivo(caminho, nomeArquivo);

        try (
            PreparedStatement st = conn.prepareStatement(sql);
            ResultSet rs = st.executeQuery();
            PDDocument document = new PDDocument()
        ) {
            PDFont fonte = PDType1Font.HELVETICA;
            PDFont negrito = PDType1Font.HELVETICA_BOLD;

            float margem = 50;
            float yInicial = 750;
            float y = yInicial;
            float espacamento = 15;

            PDPage page = new PDPage();
            document.addPage(page);

            PDPageContentStream content =
                    new PDPageContentStream(document, page);

            escreverTexto(content, margem, y, titulo, negrito, 14);

            y -= espacamento * 2;

            escreverLinha(content, y, margem, posicoes, colunas, negrito, 11);

            y -= espacamento;

            double valorTotalEstoque = 0;

            while (rs.next()) {

                if (y <= 50) {
                    content.close();

                    page = new PDPage();
                    document.addPage(page);

                    content = new PDPageContentStream(document, page);

                    y = yInicial;

                    escreverLinha(content, y, margem,
                            posicoes, colunas, negrito, 11);

                    y -= espacamento;
                }

                String[] valores = converterLinha.converter(rs);

                escreverLinha(content, y, margem,
                        posicoes, valores, fonte, 10);

                if (totalEstoque) {
                    valorTotalEstoque +=
                            rs.getInt("quantidade_estoque")
                            * rs.getDouble("preco_unitario");
                }

                y -= espacamento;
            }

            if (totalEstoque) {
                if (y <= 50) {
                    content.close();

                    page = new PDPage();
                    document.addPage(page);

                    content = new PDPageContentStream(document, page);

                    y = yInicial;
                }

                escreverTexto(content, margem, y,
                        "TOTAL ESTOQUE: R$ "
                        + String.format("%.2f", valorTotalEstoque),
                        negrito, 11);
            }

            content.close();

            document.save(arquivo);

        } catch (SQLException | IOException e) {
            throw new DbException("Erro ao gerar relatório PDF: " + e.getMessage());
        }
    }

    private File prepararArquivo(String caminho, String nome) {
        File arquivo = new File(caminho);

        if (!caminho.toLowerCase().endsWith(".pdf")) {
            arquivo = new File(arquivo, nome + ".pdf");
        }

        File diretorio = arquivo.getParentFile();

        if (diretorio != null && !diretorio.exists()) {
            diretorio.mkdirs();
        }

        return arquivo;
    }

    private void escreverTexto(
            PDPageContentStream content,
            float x,
            float y,
            String texto,
            PDFont fonte,
            float tamanho) throws IOException {

        content.beginText();
        content.setFont(fonte, tamanho);
        content.newLineAtOffset(x, y);
        content.showText(texto);
        content.endText();
    }

    private void escreverLinha(
            PDPageContentStream content,
            float y,
            float margem,
            float[] posicoes,
            String[] textos,
            PDFont fonte,
            float tamanho) throws IOException {

        for (int i = 0; i < textos.length; i++) {
            escreverTexto(content,
                    margem + posicoes[i],
                    y,
                    textos[i] == null ? "" : textos[i],
                    fonte,
                    tamanho);
        }
    }

    public void gerarRelatorioListaDePrecoPDF(
            String caminho, String nomeArquivo) {

        String sql = "SELECT nome, preco_unitario, unidade, categoria "
                + "FROM produto ORDER BY nome ASC";

        gerarRelatorio(caminho, nomeArquivo,
                "Relatório de Lista de Preços", sql,
                new String[]{"Nome", "Preço", "Unidade", "Categoria"},
                new float[]{0, 200, 300, 380},
                rs -> new String[]{
                    rs.getString("nome"),
                    String.format("R$ %.2f", rs.getDouble("preco_unitario")),
                    rs.getString("unidade"),
                    rs.getString("categoria")
                }, false);
    }

    public void gerarRelatorioBalancoFisicoFinanceiroPDF(
            String caminho, String nomeArquivo) {

        String sql = "SELECT nome, preco_unitario, quantidade_estoque "
                + "FROM produto ORDER BY nome ASC";

        gerarRelatorio(caminho, nomeArquivo,
                "Relatório de Balanço Físico-Financeiro", sql,
                new String[]{"Nome", "Qtd Estoque", "Preço Unit.", "Valor Total"},
                new float[]{0, 200, 300, 400},
                rs -> {
                    int qtd = rs.getInt("quantidade_estoque");
                    double preco = rs.getDouble("preco_unitario");

                    return new String[]{
                        rs.getString("nome"),
                        String.valueOf(qtd),
                        String.format("R$ %.2f", preco),
                        String.format("R$ %.2f", qtd * preco)
                    };
                }, true);
    }

    public void gerarRelatorioListaDePrecoAbaixoDaQuantidadeMinimaPDF(
            String caminho, String nomeArquivo) {

        String sql = "SELECT nome, quantidade_minima, quantidade_estoque "
                + "FROM produto WHERE quantidade_estoque < quantidade_minima "
                + "ORDER BY nome ASC";

        gerarRelatorio(caminho, nomeArquivo,
                "Produtos Abaixo da Quantidade Mínima", sql,
                new String[]{"Nome", "Qtd Mínima", "Qtd Estoque"},
                new float[]{0, 250, 400},
                rs -> new String[]{
                    rs.getString("nome"),
                    String.valueOf(rs.getInt("quantidade_minima")),
                    String.valueOf(rs.getInt("quantidade_estoque"))
                }, false);
    }

    public void gerarRelatorioListaDePrecoAcimaDaQuantidadeMaximaPDF(
            String caminho, String nomeArquivo) {

        String sql = "SELECT nome, quantidade_maxima, quantidade_estoque "
                + "FROM produto WHERE quantidade_estoque > quantidade_maxima "
                + "ORDER BY nome ASC";

        gerarRelatorio(caminho, nomeArquivo,
                "Produtos Acima da Quantidade Máxima", sql,
                new String[]{"Nome", "Qtd Máxima", "Qtd Estoque"},
                new float[]{0, 250, 400},
                rs -> new String[]{
                    rs.getString("nome"),
                    String.valueOf(rs.getInt("quantidade_maxima")),
                    String.valueOf(rs.getInt("quantidade_estoque"))
                }, false);
    }

    public void gerarRelatorioListaProdutoPorCategoriaPDF(
            String caminho, String nomeArquivo) {

        String sql = "SELECT c.nome AS nome_categoria, "
                + "COUNT(p.id) AS quantidade_produtos "
                + "FROM categoria c "
                + "LEFT JOIN produto p ON p.categoria = c.nome "
                + "GROUP BY c.nome ORDER BY c.nome ASC";

        gerarRelatorio(caminho, nomeArquivo,
                "Relatório de Produtos por Categoria", sql,
                new String[]{"Categoria", "Qtd Produtos"},
                new float[]{0, 400},
                rs -> new String[]{
                    rs.getString("nome_categoria"),
                    String.valueOf(rs.getInt("quantidade_produtos"))
                }, false);
    }

    public void gerarRelatorioMovimentacaoPDF(
            String caminho, String nomeArquivo) {

        String sql = "SELECT id, data, tipo, quantidade, movimentacao, status "
                + "FROM registro ORDER BY data ASC";

        gerarRelatorio(caminho, nomeArquivo,
                "Relatório de Movimentações", sql,
                new String[]{"ID", "Data", "Tipo", "Quantidade", "Movimentação", "Status"},
                new float[]{0, 80, 160, 260, 360, 460},
                rs -> {
                    java.sql.Date data = rs.getDate("data");

                    return new String[]{
                        String.valueOf(rs.getInt("id")),
                        data == null ? "" : data.toString(),
                        rs.getString("tipo"),
                        String.valueOf(rs.getInt("quantidade")),
                        rs.getString("movimentacao"),
                        rs.getString("status")
                    };
                }, false);
    }
}