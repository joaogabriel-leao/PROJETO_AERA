package br.com.aera.backend.alunos.integration;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

public class SheetsSynchronizer {
    private static final Logger log = LoggerFactory.getLogger(SheetsSynchronizer.class);
    private final SheetsClient client;
    private final StudentImportProcessor processor;
    private final String source;

    public SheetsSynchronizer(SheetsClient client, StudentImportProcessor processor, String source) {
        this.client = client;
        this.processor = processor;
        this.source = source;
    }

    @Scheduled(fixedDelayString = "${AERA_ALUNOS_SHEETS_INTERVAL_MS:60000}",
            initialDelayString = "${AERA_ALUNOS_SHEETS_INTERVAL_MS:60000}")
    public synchronized void synchronize() {
        try {
            List<List<String>> cells = client.readRows();
            if (cells.isEmpty()) return;
            var mapper = new SheetRowMapper(cells.getFirst());
            var rows = cells.stream().skip(1).map(row -> mapper.row(source, row)).filter(row -> !row.empty()).toList();
            Map<String, Set<String>> payloads = new HashMap<>();
            rows.forEach(row -> payloads.computeIfAbsent(row.responseKey(), key -> new HashSet<>()).add(row.payloadHash()));
            Map<String, Integer> totals = new HashMap<>();
            for (var row : rows) {
                String outcome = payloads.get(row.responseKey()).size() > 1 ? "AMBIGUOUS" : processor.process(mapper, row);
                totals.merge(outcome, 1, Integer::sum);
            }
            log.info("Sincronizacao de alunos concluida: {}", totals);
        } catch (SheetsAccessException ex) {
            log.warn("Sheets indisponivel ou acesso recusado; nova tentativa na proxima rodada.");
        } catch (RuntimeException ex) {
            log.warn("Sincronizacao nao concluida; verifique esquema/configuracao. Nova tentativa na proxima rodada.");
        }
    }
}
