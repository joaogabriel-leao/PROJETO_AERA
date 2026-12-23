package br.com.aera.backend.alunos.integration;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class SheetsSynchronizerTest {
    @Test
    void isolaRegistroInvalidoEContinuaAposIndisponibilidade() {
        var client = mock(SheetsClient.class);
        var processor = mock(StudentImportProcessor.class);
        var row1 = List.of("t1", "Pessoa Ficticia", "2000-01-01", "", "123", "", "", "");
        var row2 = List.of("t2", "Outra Pessoa", "2000-01-01", "", "00000000000", "Feminino", "", "");
        when(client.readRows()).thenThrow(new SheetsAccessException()).thenReturn(List.of(SheetRowMapperTest.HEADERS, row1, row2));
        when(processor.process(any(), any())).thenReturn("INVALID", "PROCESSED");
        var synchronizer = new SheetsSynchronizer(client, processor, "origem-ficticia");
        assertThatCode(synchronizer::synchronize).doesNotThrowAnyException();
        verifyNoInteractions(processor);
        synchronizer.synchronize();
        verify(processor, times(2)).process(any(), any());
    }

    @Test
    void carimbosAmbiguosNaoSaoImportados() {
        var client = mock(SheetsClient.class);
        var processor = mock(StudentImportProcessor.class);
        when(client.readRows()).thenReturn(List.of(SheetRowMapperTest.HEADERS,
                List.of("t1", "Pessoa Um", "2000-01-01"), List.of("t1", "Pessoa Dois", "2000-01-01")));
        new SheetsSynchronizer(client, processor, "fake").synchronize();
        verifyNoInteractions(processor);
    }

    @Test
    void divergenciaSomenteEmSaudeTambemTornaCarimboAmbiguo() {
        var client = mock(SheetsClient.class);
        var processor = mock(StudentImportProcessor.class);
        when(client.readRows()).thenReturn(List.of(SheetRowMapperTest.healthHeaders(),
                List.of("t1", "Pessoa Ficticia", "2000-01-01", "", "00000000000", "Feminino", "", "", "", "", "Valor um"),
                List.of("t1", "Pessoa Ficticia", "2000-01-01", "", "00000000000", "Feminino", "", "", "", "", "Valor dois")));
        new SheetsSynchronizer(client, processor, "fake").synchronize();
        verifyNoInteractions(processor);
    }

    @Test
    void desabilitadaPorPadraoMesmoEmDev() {
        new ApplicationContextRunner().withUserConfiguration(SheetsIntegrationConfig.class)
                .withPropertyValues("spring.profiles.active=dev")
                .run(context -> assertThat(context).doesNotHaveBean(SheetsClient.class).doesNotHaveBean(SheetsSynchronizer.class));
    }

    @Test
    void prodBloqueiaIntegracaoMesmoComDevAtivoEFlagLigada() {
        new ApplicationContextRunner().withUserConfiguration(SheetsIntegrationConfig.class)
                .withPropertyValues("spring.profiles.active=dev,prod", "AERA_ALUNOS_SHEETS_ENABLED=true")
                .run(context -> assertThat(context).doesNotHaveBean(SheetsClient.class).doesNotHaveBean(SheetsSynchronizer.class));
    }
}
