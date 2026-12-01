package br.com.aera.backend.common.relatorio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDate;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import br.com.aera.backend.support.AuthenticatedAdminMockMvc;
import org.springframework.context.annotation.Import;

@SpringBootTest
@AutoConfigureMockMvc
@Import(AuthenticatedAdminMockMvc.class)
class RelatoriosControllerTest {

    private static final String XLSX = "spreadsheetml";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void relatorioDeAlunosBaixaPlanilhaComOsCadastrados() throws Exception {
        mockMvc.perform(post("/alunos").contentType(MediaType.APPLICATION_JSON).content("""
                        { "fullName": "Maria Relatorio", "birthDate": "1990-03-04", "sex": "Feminino",
                          "phone": "11912345678", "status": "ATIVO" }
                        """))
                .andExpect(status().isCreated());

        MvcResult resultado = mockMvc.perform(get("/alunos/relatorio"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString(XLSX)))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Content-Disposition", containsString("alunos-")))
                .andExpect(header().string("Content-Disposition", containsString(".xlsx")))
                .andReturn();

        try (XSSFWorkbook wb = abrir(resultado)) {
            Sheet aba = wb.getSheet("Alunos");
            Row cabecalho = aba.getRow(0);
            assertThat(cabecalho.getCell(0).getStringCellValue()).isEqualTo("Código");
            assertThat(cabecalho.getCell(2).getStringCellValue()).isEqualTo("Data de nascimento");

            Row linha = linhaComValor(aba, "Nome completo", "Maria Relatorio");
            assertThat(linha.getCell(2).getLocalDateTimeCellValue().toLocalDate()).isEqualTo(LocalDate.of(1990, 3, 4));
            assertThat(textoDaColuna(linha, aba, "Telefone")).isEqualTo("11912345678");
        }
    }

    @Test
    void relatorioDePatrimonioBaixaPlanilhaComOsItensCadastrados() throws Exception {
        mockMvc.perform(post("/patrimonio").contentType(MediaType.APPLICATION_JSON).content("""
                        { "name": "Bola Relatorio", "description": "Bola oficial", "category": "Equipamento esportivo",
                          "quantity": 3, "unit": "Unidade", "condition": "NOVO", "status": "DISPONIVEL",
                          "acquisitionDate": "2024-01-10", "acquisitionValue": 1234.5 }
                        """))
                .andExpect(status().isCreated());

        MvcResult resultado = mockMvc.perform(get("/patrimonio/relatorio"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString(XLSX)))
                .andExpect(header().string("Content-Disposition", containsString("patrimonio-")))
                .andExpect(header().string("Content-Disposition", containsString(".xlsx")))
                .andReturn();

        try (XSSFWorkbook wb = abrir(resultado)) {
            Sheet aba = wb.getSheet("Patrimônio");
            Row linha = linhaComValor(aba, "Item", "Bola Relatorio");

            assertThat(textoDaColuna(linha, aba, "Estado de conservação")).isEqualTo("Novo");
            assertThat(textoDaColuna(linha, aba, "Situação")).isEqualTo("Disponível");
            assertThat(linha.getCell(indiceDaColuna(aba, "Quantidade")).getNumericCellValue()).isEqualTo(3);
            assertThat(linha.getCell(indiceDaColuna(aba, "Data de aquisição")).getLocalDateTimeCellValue().toLocalDate())
                    .isEqualTo(LocalDate.of(2024, 1, 10));
            assertThat(linha.getCell(indiceDaColuna(aba, "Valor de aquisição")).getNumericCellValue()).isEqualTo(1234.5);
        }
    }

    private static XSSFWorkbook abrir(MvcResult resultado) throws IOException {
        return new XSSFWorkbook(new ByteArrayInputStream(resultado.getResponse().getContentAsByteArray()));
    }

    private static int indiceDaColuna(Sheet aba, String titulo) {
        Row cabecalho = aba.getRow(0);
        for (Cell cell : cabecalho) {
            if (titulo.equals(cell.getStringCellValue())) {
                return cell.getColumnIndex();
            }
        }
        throw new AssertionError("Coluna nao encontrada: " + titulo);
    }

    private static Row linhaComValor(Sheet aba, String coluna, String valor) {
        int indice = indiceDaColuna(aba, coluna);
        for (int i = 1; i <= aba.getLastRowNum(); i++) {
            Row row = aba.getRow(i);
            if (row != null && row.getCell(indice) != null && valor.equals(row.getCell(indice).getStringCellValue())) {
                return row;
            }
        }
        throw new AssertionError("Linha nao encontrada: " + valor);
    }

    private static String textoDaColuna(Row linha, Sheet aba, String coluna) {
        return linha.getCell(indiceDaColuna(aba, coluna)).getStringCellValue();
    }
}
