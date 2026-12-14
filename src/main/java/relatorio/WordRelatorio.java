package relatorio;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import org.apache.poi.xwpf.usermodel.*;

import modelo.dao.db.DbException;

public class WordRelatorio {

    private final Connection conn;

    public WordRelatorio(Connection conn) {
        this.conn = conn;
    }

    @FunctionalInterface
    private interface PreencherLinha {
        void preencher(XWPFTableRow row, ResultSet rs) throws SQLException;
    }

    private void gerarRelatorio(
            String caminho,
            String nomeArquivo,
            String titulo,
            String sql,
            String[] colunas,
            PreencherLinha preencherLinha,
            boolean totalEstoque) {

        File arquivo = prepararArquivo(caminho, nomeArquivo);

        try (
            PreparedStatement st = conn.prepareStatement(sql);
            ResultSet rs = st.executeQuery();
            XWPFDocument document = new XWPFDocument()
        ) {
            XWPFParagraph paragrafo = document.createParagraph();
            paragrafo.setAlignment(ParagraphAlignment.CENTER);

            XWPFRun run = paragrafo.createRun();
            run.setText(titulo);
            run.setBold(true);
            run.setFontSize(16);

            document.createParagraph();

            XWPFTable table = document.createTable();

            XWPFTableRow header = table.getRow(0);

            for (int i = 0; i < colunas.length; i++) {
                if (i == 0) {
                    header.getCell(0).setText(colunas[i]);
                } else {
                    header.addNewTableCell().setText(colunas[i]);
                }
            }

            double valorTotalEstoque = 0;

            while (rs.next()) {
                XWPFTableRow row = table.createRow();

                preencherLinha.preencher(row, rs);

                if (totalEstoque) {
                    valorTotalEstoque +=
                            rs.getInt("quantidade_estoque")
                            * rs.getDouble("preco_unitario");
                }
            }

            if (totalEstoque) {
                XWPFTableRow totalRow = table.createRow();
                totalRow.getCell(2).setText("TOTAL:");
                totalRow.getCell(3).setText(
                        String.format("R$ %.2f", valorTotalEstoque));
            }

            for (XWPFTableRow row : table.getRows()) {
                for (XWPFTableCell cell : row.getTableCells()) {
                    for (XWPFParagraph p : cell.getParagraphs()) {
                        p.setAlignment(ParagraphAlignment.CENTER);
                    }
                }
            }

            try (FileOutputStream out = new FileOutputStream(arquivo)) {
                document.write(out);
            }

        } catch (SQLException | IOException e) {
            throw new DbException("Erro ao gerar relatório Word: " + e.getMessage());
        }
    }

    private File prepararArquivo(String caminho, String nome) {
        File arquivo = new File(caminho);

        if (!caminho.toLowerCase().endsWith(".docx")) {
            arquivo = new File(arquivo, nome + ".docx");
        }

        File diretorio = arquivo.getParentFile();

        if (diretorio != null && !diretorio.exists()) {
            diretorio.mkdirs();
        }

        return arquivo;
    }

    public void gerarRelatorioListaDePrecoDoc(
            String caminho, String nomeArquivo) {

        String sql = "SELECT nome, preco_unitario, unidade, categoria "
                + "FROM produto ORDER BY nome ASC";

        gerarRelatorio(caminho, nomeArquivo,
                "Relatório de Lista de Preços", sql,
                new String[]{"Nome", "Preço Unitário", "Unidade", "Categoria"},
                (row, rs) -> {
                    row.getCell(0).setText(rs.getString("nome"));
                    row.getCell(1).setText(String.format("R$ %.2f",
                            rs.getDouble("preco_unitario")));
                    row.getCell(2).setText(rs.getString("unidade"));
                    row.getCell(3).setText(rs.getString("categoria"));
                }, false);
    }

    public void gerarRelatorioBalancoFisicoFinanceiroDOC(
            String caminho, String nomeArquivo) {

        String sql = "SELECT nome, preco_unitario, quantidade_estoque "
                + "FROM produto ORDER BY nome ASC";

        gerarRelatorio(caminho, nomeArquivo,
                "Relatório de Balanço Físico-Financeiro", sql,
                new String[]{"Nome", "Preço Unitário", "Quantidade em Estoque", "Valor Total"},
                (row, rs) -> {
                    int quantidade = rs.getInt("quantidade_estoque");
                    double preco = rs.getDouble("preco_unitario");

                    row.getCell(0).setText(rs.getString("nome"));
                    row.getCell(1).setText(String.format("R$ %.2f", preco));
                    row.getCell(2).setText(String.valueOf(quantidade));
                    row.getCell(3).setText(
                            String.format("R$ %.2f", quantidade * preco));
                }, true);
    }

    public void gerarRelatorioListaDePrecoAbaixoDaQuantidadeMinimaDoc(
            String caminho, String nomeArquivo) {

        String sql = "SELECT nome, quantidade_minima, quantidade_estoque "
                + "FROM produto WHERE quantidade_estoque < quantidade_minima "
                + "ORDER BY nome ASC";

        gerarRelatorio(caminho, nomeArquivo,
                "Relatório de Produtos Abaixo da Quantidade Mínima", sql,
                new String[]{"Nome", "Quantidade Mínima", "Quantidade em Estoque"},
                (row, rs) -> {
                    row.getCell(0).setText(rs.getString("nome"));
                    row.getCell(1).setText(String.valueOf(rs.getInt("quantidade_minima")));
                    row.getCell(2).setText(String.valueOf(rs.getInt("quantidade_estoque")));
                }, false);
    }

    public void gerarRelatorioListaDePrecoAcimaDaQuantidadeMaximaDoc(
            String caminho, String nomeArquivo) {

        String sql = "SELECT nome, quantidade_maxima, quantidade_estoque "
                + "FROM produto WHERE quantidade_estoque > quantidade_maxima "
                + "ORDER BY nome ASC";

        gerarRelatorio(caminho, nomeArquivo,
                "Relatório de Produtos Acima da Quantidade Máxima", sql,
                new String[]{"Nome", "Quantidade Máxima", "Quantidade em Estoque"},
                (row, rs) -> {
                    row.getCell(0).setText(rs.getString("nome"));
                    row.getCell(1).setText(String.valueOf(rs.getInt("quantidade_maxima")));
                    row.getCell(2).setText(String.valueOf(rs.getInt("quantidade_estoque")));
                }, false);
    }

    public void gerarRelatorioListaProdutoPorCategoriaDoc(
            String caminho, String nomeArquivo) {

        String sql = "SELECT c.nome AS nome_categoria, "
                + "COUNT(p.id) AS quantidade_produtos "
                + "FROM categoria c "
                + "LEFT JOIN produto p ON p.categoria = c.nome "
                + "GROUP BY c.nome ORDER BY c.nome ASC";

        gerarRelatorio(caminho, nomeArquivo,
                "Relatório de Produtos por Categoria", sql,
                new String[]{"Categoria", "Quantidade Produtos"},
                (row, rs) -> {
                    row.getCell(0).setText(rs.getString("nome_categoria"));
                    row.getCell(1).setText(String.valueOf(rs.getInt("quantidade_produtos")));
                }, false);
    }

    public void gerarRelatorioMovimentacaoDoc(
            String caminho, String nomeArquivo) {

        String sql = "SELECT id, data, tipo, quantidade, movimentacao, status "
                + "FROM registro ORDER BY data ASC";

        gerarRelatorio(caminho, nomeArquivo,
                "Relatório de Movimentações de Produtos", sql,
                new String[]{"ID", "Data", "Tipo", "Quantidade", "Movimentação", "Status"},
                (row, rs) -> {
                    row.getCell(0).setText(String.valueOf(rs.getInt("id")));

                    java.sql.Date data = rs.getDate("data");
                    row.getCell(1).setText(data == null ? "" : data.toString());

                    row.getCell(2).setText(rs.getString("tipo"));
                    row.getCell(3).setText(String.valueOf(rs.getInt("quantidade")));
                    row.getCell(4).setText(rs.getString("movimentacao"));
                    row.getCell(5).setText(rs.getString("status"));
                }, false);
    }
}