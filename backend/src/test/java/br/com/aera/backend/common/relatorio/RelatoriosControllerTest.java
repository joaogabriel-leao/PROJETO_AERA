package br.com.aera.backend.common.relatorio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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

    @Autowired
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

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

    @Test
    void relatorioDePatrimonioMostraSeOItemEstaArquivado() throws Exception {
        MvcResult criado = mockMvc.perform(post("/patrimonio").contentType(MediaType.APPLICATION_JSON).content("""
                        { "name": "Cadeira Arquivada Relatorio", "description": "Cadeira", "category": "Movel",
                          "quantity": 1, "unit": "Unidade", "condition": "BOM", "status": "DISPONIVEL",
                          "acquisitionDate": "2024-01-10" }
                        """))
                .andExpect(status().isCreated())
                .andReturn();
        String id = objectMapper.readTree(criado.getResponse().getContentAsString()).get("id").asText();
        mockMvc.perform(patch("/patrimonio/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"archived\": true }"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/patrimonio").contentType(MediaType.APPLICATION_JSON).content("""
                        { "name": "Mesa Ativa Relatorio", "description": "Mesa", "category": "Movel",
                          "quantity": 1, "unit": "Unidade", "condition": "BOM", "status": "DISPONIVEL",
                          "acquisitionDate": "2024-01-10" }
                        """))
                .andExpect(status().isCreated());

        MvcResult resultado = mockMvc.perform(get("/patrimonio/relatorio"))
                .andExpect(status().isOk())
                .andReturn();

        try (XSSFWorkbook wb = abrir(resultado)) {
            Sheet aba = wb.getSheet("Patrimônio");
            Row arquivado = linhaComValor(aba, "Item", "Cadeira Arquivada Relatorio");
            assertThat(textoDaColuna(arquivado, aba, "Arquivado")).isEqualTo("Sim");
            Row ativo = linhaComValor(aba, "Item", "Mesa Ativa Relatorio");
            assertThat(textoDaColuna(ativo, aba, "Arquivado")).isEqualTo("Não");
        }
    }

    @Test
    void relatorioDePatrocinadoresBaixaPlanilhaComOsCadastrados() throws Exception {
        mockMvc.perform(post("/patrocinadores").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"name\": \"Empresa Relatorio Doadora\", \"cnpj\": \"12.345.678/0001-90\", \"contactName\": \"Ana\" }"))
                .andExpect(status().isCreated());

        MvcResult resultado = mockMvc.perform(get("/patrocinadores/relatorio"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString(XLSX)))
                .andExpect(header().string("Content-Disposition", containsString("patrocinadores-")))
                .andReturn();

        try (XSSFWorkbook wb = abrir(resultado)) {
            Sheet aba = wb.getSheet("Patrocinadores");
            Row linha = linhaComValor(aba, "Empresa", "Empresa Relatorio Doadora");
            assertThat(textoDaColuna(linha, aba, "CNPJ")).isEqualTo("12345678000190");
            assertThat(textoDaColuna(linha, aba, "Responsável")).isEqualTo("Ana");
        }
    }

    @Test
    void relatorioDePatrimonioMostraOPatrocinadorDoItem() throws Exception {
        MvcResult patrocinador = mockMvc.perform(post("/patrocinadores").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"name\": \"Doadora Planilha\" }"))
                .andExpect(status().isCreated())
                .andReturn();
        String sponsorId = objectMapper.readTree(patrocinador.getResponse().getContentAsString()).get("id").asText();
        mockMvc.perform(post("/patrimonio").contentType(MediaType.APPLICATION_JSON).content("""
                        { "name": "Item Doado Relatorio", "description": "Doado", "category": "Movel",
                          "quantity": 1, "unit": "Unidade", "condition": "BOM", "status": "DISPONIVEL",
                          "acquisitionDate": "2024-01-10", "sponsorId": "%s" }
                        """.formatted(sponsorId)))
                .andExpect(status().isCreated());

        MvcResult resultado = mockMvc.perform(get("/patrimonio/relatorio"))
                .andExpect(status().isOk())
                .andReturn();

        try (XSSFWorkbook wb = abrir(resultado)) {
            Sheet aba = wb.getSheet("Patrimônio");
            Row doado = linhaComValor(aba, "Item", "Item Doado Relatorio");
            assertThat(textoDaColuna(doado, aba, "Patrocinador")).isEqualTo("Doadora Planilha");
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
