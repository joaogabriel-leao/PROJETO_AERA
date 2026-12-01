package br.com.aera.backend.common.relatorio;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Gera relatorios em planilha Excel (.xlsx).
 *
 * <p>Os tipos dos valores viram tipos de celula: {@link LocalDate} vira data
 * (dd/mm/aaaa), {@link BigDecimal} vira numero com duas casas, {@link Integer}
 * vira numero e o resto vira texto. Textos ficam como texto puro, entao uma
 * celula como "=SOMA(...)" vinda do cadastro nao e executada pelo Excel.</p>
 *
 * <p>As colunas tem largura calculada a partir do conteudo, para datas e
 * numeros nunca aparecerem como "#####".</p>
 */
public final class RelatorioPlanilha {

    static final String MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private static final String FORMATO_DATA = "dd/mm/yyyy";
    private static final String FORMATO_MOEDA = "#,##0.00";
    private static final int LARGURA_MINIMA = 8;
    private static final int LARGURA_MAXIMA = 45;
    private static final int LARGURA_DATA = 12;
    private static final int LARGURA_NUMERO = 14;

    /**
     * Uma aba: nome, cabecalho e linhas. Cada valor deve ser String, Integer,
     * BigDecimal, LocalDate ou null (celula vazia).
     */
    public record Tabela(String nomeAba, List<String> cabecalho, List<List<Object>> linhas) {
    }

    private RelatorioPlanilha() {
    }

    /** Monta o arquivo .xlsx em memoria. */
    public static byte[] gerar(Tabela tabela) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(tabela.nomeAba());
            int colunas = tabela.cabecalho().size();
            int[] larguras = new int[colunas];

            CellStyle estiloCabecalho = estiloCabecalho(workbook);
            CellStyle estiloData = workbook.createCellStyle();
            estiloData.setDataFormat(workbook.getCreationHelper().createDataFormat().getFormat(FORMATO_DATA));
            CellStyle estiloMoeda = workbook.createCellStyle();
            estiloMoeda.setDataFormat(workbook.getCreationHelper().createDataFormat().getFormat(FORMATO_MOEDA));

            Row cabecalho = sheet.createRow(0);
            for (int i = 0; i < colunas; i++) {
                String titulo = tabela.cabecalho().get(i);
                Cell cell = cabecalho.createCell(i);
                cell.setCellValue(titulo);
                cell.setCellStyle(estiloCabecalho);
                larguras[i] = larguraTexto(titulo);
            }

            int numeroLinha = 1;
            for (List<Object> linha : tabela.linhas()) {
                Row row = sheet.createRow(numeroLinha++);
                for (int i = 0; i < colunas; i++) {
                    Object valor = i < linha.size() ? linha.get(i) : null;
                    if (valor == null) {
                        continue;
                    }
                    Cell cell = row.createCell(i);
                    if (valor instanceof LocalDate data) {
                        cell.setCellValue(data);
                        cell.setCellStyle(estiloData);
                        larguras[i] = Math.max(larguras[i], LARGURA_DATA);
                    } else if (valor instanceof BigDecimal dinheiro) {
                        cell.setCellValue(dinheiro.doubleValue());
                        cell.setCellStyle(estiloMoeda);
                        larguras[i] = Math.max(larguras[i], LARGURA_NUMERO);
                    } else if (valor instanceof Integer numero) {
                        cell.setCellValue(numero);
                        larguras[i] = Math.max(larguras[i], LARGURA_NUMERO);
                    } else {
                        String texto = valor.toString();
                        cell.setCellValue(texto);
                        larguras[i] = Math.max(larguras[i], larguraTexto(texto));
                    }
                }
            }

            for (int i = 0; i < colunas; i++) {
                sheet.setColumnWidth(i, Math.min(larguras[i], LARGURA_MAXIMA) * 256);
            }
            sheet.createFreezePane(0, 1);
            sheet.setAutoFilter(new CellRangeAddress(0, Math.max(numeroLinha - 1, 0), 0, colunas - 1));

            workbook.write(saida);
            return saida.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Falha ao gerar o relatorio em planilha.", e);
        }
    }

    /** Resposta HTTP de download, com nome de arquivo datado (ex.: alunos-2025-01-31.xlsx). */
    public static ResponseEntity<byte[]> resposta(String nomeBase, Tabela tabela) {
        String arquivo = nomeBase + "-" + LocalDate.now() + ".xlsx";
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(MIME_XLSX))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(arquivo, java.nio.charset.StandardCharsets.UTF_8).build().toString())
                .body(gerar(tabela));
    }

    private static CellStyle estiloCabecalho(XSSFWorkbook workbook) {
        Font negrito = workbook.createFont();
        negrito.setBold(true);
        CellStyle estilo = workbook.createCellStyle();
        estilo.setFont(negrito);
        return estilo;
    }

    private static int larguraTexto(String texto) {
        return Math.max(LARGURA_MINIMA, Math.min(texto.length() + 2, LARGURA_MAXIMA));
    }
}
