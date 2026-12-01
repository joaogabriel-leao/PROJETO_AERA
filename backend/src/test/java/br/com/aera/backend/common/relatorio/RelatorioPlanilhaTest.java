package br.com.aera.backend.common.relatorio;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class RelatorioPlanilhaTest {

    @Test
    void geraAbaComTiposDeCelulaCorretos() throws IOException {
        var tabela = new RelatorioPlanilha.Tabela("Teste",
                List.of("Nome", "Data", "Valor", "Quantidade", "Observacao"),
                List.of(
                        Arrays.<Object>asList("João", LocalDate.of(2024, 1, 5), new BigDecimal("1234.5"), 3, null),
                        Arrays.<Object>asList("=HYPERLINK(\"x\")", null, null, null, "ok")));

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(RelatorioPlanilha.gerar(tabela)))) {
            Sheet sheet = wb.getSheet("Teste");

            assertThat(sheet.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Nome");
            assertThat(wb.getFontAt(sheet.getRow(0).getCell(0).getCellStyle().getFontIndex()).getBold()).isTrue();

            assertThat(sheet.getRow(1).getCell(1).getLocalDateTimeCellValue().toLocalDate())
                    .isEqualTo(LocalDate.of(2024, 1, 5));
            assertThat(sheet.getRow(1).getCell(1).getCellStyle().getDataFormatString()).isEqualTo("dd/mm/yyyy");

            assertThat(sheet.getRow(1).getCell(2).getNumericCellValue()).isEqualTo(1234.5);
            assertThat(sheet.getRow(1).getCell(2).getCellStyle().getDataFormatString()).isEqualTo("#,##0.00");

            assertThat(sheet.getRow(1).getCell(3).getNumericCellValue()).isEqualTo(3);
            assertThat(sheet.getRow(1).getCell(4)).isNull();

            // Texto que parece formula continua texto.
            assertThat(sheet.getRow(2).getCell(0).getCellType()).isEqualTo(CellType.STRING);
            assertThat(sheet.getRow(2).getCell(0).getStringCellValue()).isEqualTo("=HYPERLINK(\"x\")");
            assertThat(sheet.getRow(2).getCell(1)).isNull();
        }
    }

    @Test
    void colunaDeDataTemLarguraSuficienteParaAData() throws IOException {
        var tabela = new RelatorioPlanilha.Tabela("Teste", List.of("Data"),
                List.of(List.<Object>of(LocalDate.of(2024, 1, 5))));

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(RelatorioPlanilha.gerar(tabela)))) {
            int largura = wb.getSheet("Teste").getColumnWidth(0);
            // 10 caracteres da data (dd/mm/yyyy) precisam caber na coluna.
            assertThat(largura).isGreaterThanOrEqualTo(12 * 256);
        }
    }

    @Test
    void cabecalhoFicaFixoEComFiltro() throws IOException {
        var tabela = new RelatorioPlanilha.Tabela("Teste", List.of("A", "B"), List.of(List.<Object>of("x", "y")));

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(RelatorioPlanilha.gerar(tabela)))) {
            Sheet sheet = wb.getSheet("Teste");
            assertThat(sheet.getPaneInformation()).isNotNull();
            assertThat(sheet.getPaneInformation().isFreezePane()).isTrue();
            assertThat(((XSSFSheet) sheet).getCTWorksheet().isSetAutoFilter()).isTrue();
        }
    }
}
