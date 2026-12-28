package br.com.aera.backend.alunos.integration;

import br.com.aera.backend.alunos.domain.StudentStatus;
import br.com.aera.backend.alunos.dto.StudentCreateRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SheetRowMapper {
    private static final DateTimeFormatter BRAZILIAN_DATE = DateTimeFormatter.ofPattern("d/M/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final Map<String, List<String>> ALIASES = Map.of(
            "timestamp", List.of("Carimbo de data/hora", "Timestamp", "Data e hora"),
            "fullName", List.of("Nome completo", "Nome completo do aluno"),
            "birthDate", List.of("Data de nascimento", "Data de nascimento do aluno"),
            "email", List.of("E-mail", "Email", "Endereco de e-mail"),
            "phone", List.of("Telefone", "Telefone de contato", "Telefone do aluno"),
            "sex", List.of("Sexo"),
            "guardianName", List.of("Nome do responsavel", "Nome completo do responsavel",
                    "Nome do responsavel (Para menores de idade)"),
            "guardianPhone", List.of("Telefone do responsavel", "Telefone do responsavel (Para menores de idade)"));
    private static final Map<String, List<String>> OPTIONAL_ALIASES = Map.of(
            "allergies", List.of("O aluno possui alguma alergia? Se sim, qual?"),
            "foodRestrictions", List.of("O aluno possui alguma intolerância ou restrição alimentar? Se sim, qual?"),
            "disability", List.of("O aluno possui alguma deficiência? Se sim, qual?"));
    private final Map<String, Integer> columns = new HashMap<>();

    public SheetRowMapper(List<String> headers) {
        registerColumns(headers, ALIASES, true);
        registerColumns(headers, OPTIONAL_ALIASES, false);
    }

    private void registerColumns(List<String> headers, Map<String, List<String>> mappings, boolean required) {
        mappings.forEach((field, aliases) -> {
            for (int i = 0; i < headers.size(); i++) {
                String header = headerKey(headers.get(i));
                if (aliases.stream().map(SheetRowMapper::headerKey).anyMatch(header::equals)) {
                    if (columns.put(field, i) != null) throw new IllegalArgumentException("Cabecalhos ambiguos.");
                }
            }
            if (required && !columns.containsKey(field)) throw new IllegalArgumentException("Cabecalho obrigatorio ausente.");
        });
    }

    public record Row(String responseKey, String payloadHash, String timestamp, Map<String, String> fields) {
        public boolean empty() { return fields.values().stream().allMatch(String::isBlank) && timestamp.isBlank(); }
    }

    public Row row(String source, List<String> cells) {
        Map<String, String> values = new HashMap<>();
        columns.forEach((field, index) -> values.put(field, index < cells.size() ? cells.get(index).strip() : ""));
        // Campos opcionais vazios preservam o fingerprint de planilhas anteriores.
        OPTIONAL_ALIASES.keySet().forEach(field -> values.putIfAbsent(field, ""));
        List<String> payloadValues = new ArrayList<>(ALIASES.keySet().stream().sorted().map(values::get).toList());
        OPTIONAL_ALIASES.keySet().stream().sorted().filter(field -> !values.get(field).isBlank()).forEach(field -> {
            payloadValues.add(field);
            payloadValues.add(values.get(field));
        });
        String payload = hash(payloadValues.toArray(String[]::new));
        String timestamp = values.get("timestamp");
        String key = timestamp.isBlank() ? hash(source, "missing-timestamp", payload) : hash(source, timestamp);
        return new Row(key, payload, timestamp, Map.copyOf(values));
    }

    public StudentCreateRequest request(Row row) {
        if (row.timestamp().isBlank()) throw new IllegalArgumentException("Carimbo obrigatorio ausente.");
        Map<String, String> f = row.fields();
        return new StudentCreateRequest(f.get("fullName"), birthDate(f.get("birthDate")), f.get("sex"),
                null, null, null, null, null, null, phone(f.get("phone")), null,
                blankToNull(f.get("email")), blankToNull(f.get("guardianName")), null,
                phone(f.get("guardianPhone")), null, null, null, null, null, null,
                StudentStatus.ATIVO, null, null, blankToNull(f.get("allergies")), null,
                blankToNull(f.get("foodRestrictions")), blankToNull(f.get("disability")));
    }

    public static String studentKey(StudentCreateRequest request) {
        return hash(Normalizer.normalize(request.fullName(), Normalizer.Form.NFKC)
                .strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT), request.birthDate().toString());
    }

    public static LocalDate birthDate(String text) {
        try {
            return text.contains("/") ? LocalDate.parse(text, BRAZILIAN_DATE) : LocalDate.parse(text);
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("Data invalida.");
        }
    }

    public static String phone(String text) {
        if (text == null || text.isBlank()) return null;
        // Apenas separadores conhecidos sao removidos; letras nao viram um telefone valido.
        if (!text.matches("[+0-9().\\s-]+")) throw new IllegalArgumentException("Telefone invalido.");
        String digits = text.replaceAll("[^0-9]", "");
        if (digits.length() == 13 && digits.startsWith("55")) digits = digits.substring(2);
        return digits;
    }

    private static String blankToNull(String value) { return value.isBlank() ? null : value; }

    private static String headerKey(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    public static String hash(String... values) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (String value : values) {
                byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
                digest.update((bytes.length + ":").getBytes(StandardCharsets.UTF_8));
                digest.update(bytes);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 indisponivel.");
        }
    }
}
