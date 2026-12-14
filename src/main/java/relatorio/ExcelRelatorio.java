package relatorio;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import modelo.dao.db.DbException;

public class ExcelRelatorio {

    private final Connection conn;

    public ExcelRelatorio(Connection conn) {
        this.conn = conn;
    }

    @FunctionalInterface
    private interface PreencherLinha {
        void preencher(Row row, ResultSet rs) throws SQLException;
    }

    private void gerarRelatorio(
            String caminho,
            String nomePlanilha,
            String sql,
            String[] colunas,
            PreencherLinha preencherLinha,
            boolean totalEstoque) {

        File arquivo = prepararArquivo(caminho, nomePlanilha);

        try (
            PreparedStatement st = conn.prepareStatement(sql);
            ResultSet rs = st.executeQuery();
            Workbook workbook = new XSSFWorkbook()
        ) {
            Sheet sheet = workbook.createSheet(nomePlanilha);

            Row header = sheet.createRow(0);

            for (int i = 0; i < colunas.length; i++) {
                header.createCell(i).setCellValue(colunas[i]);
            }

            int numeroLinha = 1;
            double valorTotalEstoque = 0;

            while (rs.next()) {
                Row row = sheet.createRow(numeroLinha++);

                preencherLinha.preencher(row, rs);

                if (totalEstoque) {
                    valorTotalEstoque +=
                            rs.getInt("quantidade_estoque")
                            * rs.getDouble("preco_unitario");
                }
            }

            if (totalEstoque) {
                Row totalRow = sheet.createRow(numeroLinha);
                totalRow.createCell(2).setCellValue("TOTAL:");
                totalRow.createCell(3).setCellValue(valorTotalEstoque);
            }

            for (int i = 0; i < colunas.length; i++) {
                sheet.autoSizeColumn(i);
            }

            try (FileOutputStream out = new FileOutputStream(arquivo)) {
                workbook.write(out);
            }

        } catch (SQLException | IOException e) {
            throw new DbException("Erro ao gerar relatório Excel: " + e.getMessage());
        }
    }

    private File prepararArquivo(String caminho, String nome) {
        File arquivo = new File(caminho);

        if (!caminho.toLowerCase().endsWith(".xlsx")) {
            arquivo = new File(arquivo, nome + ".xlsx");
        }

        File diretorio = arquivo.getParentFile();

        if (diretorio != null && !diretorio.exists()) {
            diretorio.mkdirs();
        }

        return arquivo;
    }

    public void gerarRelatorioListaDePrecoExcel(
            String caminho, String nomePlanilha) {

        String sql = "SELECT nome, preco_unitario, unidade, categoria "
                + "FROM produto ORDER BY nome ASC";

        gerarRelatorio(caminho, nomePlanilha, sql,
                new String[]{"Nome", "Preço Unitário", "Unidade", "Categoria"},
                (row, rs) -> {
                    row.createCell(0).setCellValue(rs.getString("nome"));
                    row.createCell(1).setCellValue(rs.getDouble("preco_unitario"));
                    row.createCell(2).setCellValue(rs.getString("unidade"));
                    row.createCell(3).setCellValue(rs.getString("categoria"));
                }, false);
    }

    public void gerarRelatorioBalancoFisicoFinanceiroExcel(
            String caminho, String nomePlanilha) {

        String sql = "SELECT nome, preco_unitario, quantidade_estoque "
                + "FROM produto ORDER BY nome ASC";

        gerarRelatorio(caminho, nomePlanilha, sql,
                new String[]{"Nome", "Quantidade em Estoque", "Preço Unitário", "Valor Total"},
                (row, rs) -> {
                    int quantidade = rs.getInt("quantidade_estoque");
                    double preco = rs.getDouble("preco_unitario");

                    row.createCell(0).setCellValue(rs.getString("nome"));
                    row.createCell(1).setCellValue(quantidade);
                    row.createCell(2).setCellValue(preco);
                    row.createCell(3).setCellValue(quantidade * preco);
                }, true);
    }

    public void gerarRelatorioListaDePrecoAbaixoDaQuantidadeMinimaExcel(
            String caminho, String nomePlanilha) {

        String sql = "SELECT nome, quantidade_minima, quantidade_estoque "
                + "FROM produto WHERE quantidade_estoque < quantidade_minima "
                + "ORDER BY nome ASC";

        gerarRelatorio(caminho, nomePlanilha, sql,
                new String[]{"Nome", "Quantidade Mínima", "Quantidade Estoque"},
                (row, rs) -> {
                    row.createCell(0).setCellValue(rs.getString("nome"));
                    row.createCell(1).setCellValue(rs.getInt("quantidade_minima"));
                    row.createCell(2).setCellValue(rs.getInt("quantidade_estoque"));
                }, false);
    }

    public void gerarRelatorioListaDePrecoAcimaDaQuantidadeMaximaExcel(
            String caminho, String nomePlanilha) {

        String sql = "SELECT nome, quantidade_maxima, quantidade_estoque "
                + "FROM produto WHERE quantidade_estoque > quantidade_maxima "
                + "ORDER BY nome ASC";

        gerarRelatorio(caminho, nomePlanilha, sql,
                new String[]{"Nome", "Quantidade Máxima", "Quantidade Estoque"},
                (row, rs) -> {
                    row.createCell(0).setCellValue(rs.getString("nome"));
                    row.createCell(1).setCellValue(rs.getInt("quantidade_maxima"));
                    row.createCell(2).setCellValue(rs.getInt("quantidade_estoque"));
                }, false);
    }

    public void gerarRelatorioListaProdutoPorCategoriaExcel(
            String caminho, String nomePlanilha) {

        String sql = "SELECT c.nome AS nome_categoria, "
                + "COUNT(p.id) AS quantidade_produtos "
                + "FROM categoria c "
                + "LEFT JOIN produto p ON p.categoria = c.nome "
                + "GROUP BY c.nome ORDER BY c.nome ASC";

        gerarRelatorio(caminho, nomePlanilha, sql,
                new String[]{"Categoria", "Quantidade Produtos"},
                (row, rs) -> {
                    row.createCell(0).setCellValue(rs.getString("nome_categoria"));
                    row.createCell(1).setCellValue(rs.getInt("quantidade_produtos"));
                }, false);
    }

    public void gerarRelatorioMovimentacaoExcel(
            String caminho, String nomePlanilha) {

        String sql = "SELECT id, data, tipo, quantidade, movimentacao, status "
                + "FROM registro ORDER BY data ASC";

        gerarRelatorio(caminho, nomePlanilha, sql,
                new String[]{"ID", "Data", "Tipo", "Quantidade", "Movimentação", "Status"},
                (row, rs) -> {
                    row.createCell(0).setCellValue(rs.getInt("id"));

                    java.sql.Date data = rs.getDate("data");
                    row.createCell(1).setCellValue(data == null ? "" : data.toString());

                    row.createCell(2).setCellValue(rs.getString("tipo"));
                    row.createCell(3).setCellValue(rs.getInt("quantidade"));
                    row.createCell(4).setCellValue(rs.getString("movimentacao"));
                    row.createCell(5).setCellValue(rs.getString("status"));
                }, false);
    }
}
