package br.com.aera.backend.alunos.integration;

import static org.assertj.core.api.Assertions.*;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class SheetRowMapperTest {
    static final List<String> HEALTH_HEADERS = List.of(
            "O aluno possui alguma alergia? Se sim, qual?",
            "O aluno possui alguma intolerância ou restrição alimentar? Se sim, qual?",
            "O aluno possui alguma deficiência? Se sim, qual?");

    static List<String> healthHeaders() {
        var headers = new java.util.ArrayList<>(HEADERS);
        headers.addAll(HEALTH_HEADERS);
        return headers;
    }
    static final List<String> HEADERS = List.of("Carimbo de data/hora", "Nome completo", "Data de nascimento",
            "E-mail", "Telefone", "Sexo", "Nome do responsável", "Telefone do responsável");

    @Test
    void converteDatasEstritasETelefonesSemInventarDigitos() {
        assertThat(SheetRowMapper.birthDate("9/2/2000")).isEqualTo(LocalDate.of(2000, 2, 9));
        assertThat(SheetRowMapper.birthDate("2000-02-09")).isEqualTo(LocalDate.of(2000, 2, 9));
        assertThatThrownBy(() -> SheetRowMapper.birthDate("31/02/2000")).isInstanceOf(IllegalArgumentException.class);
        assertThat(SheetRowMapper.phone("+55 (00) 00000-0000")).isEqualTo("00000000000");
        assertThat(SheetRowMapper.phone("(00) 0000-0000")).hasSize(10);
        assertThatThrownBy(() -> SheetRowMapper.phone("telefone 00000000000")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void identificaCabecalhosPorNomeMesmoReordenadosComAcentos() {
        var headers = List.of("Sexo", "Telefone", "Nome completo", "E-mail", "Telefone do responsável",
                "Data de nascimento", "Carimbo de data/hora", "Nome do responsável");
        var mapper = new SheetRowMapper(headers);
        var request = mapper.request(mapper.row("ficticia", List.of("Feminino", "00000000000", "Pessoa Ficticia",
                "pessoa@example.invalid", "", "2000-01-01", "01/01/2026 10:00:00", "")));
        assertThat(request.fullName()).isEqualTo("Pessoa Ficticia");
        assertThat(request.status().name()).isEqualTo("ATIVO");
    }

    @Test
    void rejeitaEsquemaAusenteOuAmbiguo() {
        assertThatThrownBy(() -> new SheetRowMapper(List.of("Nome completo"))).isInstanceOf(IllegalArgumentException.class);
        var headers = new java.util.ArrayList<>(HEADERS);
        headers.add("Email");
        assertThatThrownBy(() -> new SheetRowMapper(headers)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aceitaEspacosExternosEQualificacaoDasPerguntasDeResponsavel() {
        var headers = List.of("Carimbo de data/hora", "Nome completo", "  Data de nascimento  ",
                "E-mail ", "  Telefone  ", "Sexo", "Nome do responsável (Para menores de idade)",
                "Telefone do responsável (Para menores de idade)");
        assertThatCode(() -> new SheetRowMapper(headers)).doesNotThrowAnyException();
    }

    @Test
    void preservaChavesEFingerprintAnteriorQuandoNovasColunasEstaoVazias() {
        var cells = List.of("t1", "Pessoa Ficticia", "2000-01-01", "", "00000000000", "Feminino", "", "");
        var oldMapper = new SheetRowMapper(HEADERS);
        var old = oldMapper.row("origem", cells);
        assertThat(old.payloadHash()).isEqualTo(SheetRowMapper.hash(
                "2000-01-01", "", "Pessoa Ficticia", "", "", "00000000000", "Feminino", "t1"));
        var newMapper = new SheetRowMapper(healthHeaders());
        var emptyCells = new java.util.ArrayList<>(cells);
        emptyCells.addAll(List.of(" ", "", ""));
        assertThat(newMapper.row("origem", emptyCells)).isEqualTo(old);
        assertThat(newMapper.row("origem", cells)).isEqualTo(old);
        var request = newMapper.request(old);
        assertThat(request.allergies()).isNull();
        assertThat(request.foodRestrictions()).isNull();
        assertThat(request.disability()).isNull();
        var missingTimestamp = new java.util.ArrayList<>(cells);
        missingTimestamp.set(0, "");
        assertThat(newMapper.row("origem", missingTimestamp)).isEqualTo(oldMapper.row("origem", missingTimestamp));
    }

    @Test
    void mapeiaPerguntasExatasReordenadasEIgnoraLimitacoesFisicas() {
        var headers = healthHeaders();
        var cells = new java.util.ArrayList<>(List.of("t1", "Pessoa Ficticia", "2000-01-01", "",
                "00000000000", "Feminino", "", "", " Alergia ficticia ", "Restricao ficticia", "Deficiencia ficticia"));
        java.util.Collections.reverse(headers);
        java.util.Collections.reverse(cells);
        var mapper = new SheetRowMapper(headers);
        var request = mapper.request(mapper.row("origem", cells));
        assertThat(request.allergies()).isEqualTo("Alergia ficticia");
        assertThat(request.foodRestrictions()).isEqualTo("Restricao ficticia");
        assertThat(request.disability()).isEqualTo("Deficiencia ficticia");
        assertThat(request.physicalLimitations()).isNull();
        headers.add(HEALTH_HEADERS.getFirst());
        assertThatThrownBy(() -> new SheetRowMapper(headers)).isInstanceOf(IllegalArgumentException.class);
    }
}
