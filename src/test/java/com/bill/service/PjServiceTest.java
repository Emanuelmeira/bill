package com.bill.service;

import com.bill.model.PjEntry;
import com.bill.model.PjSubmission;
import com.bill.repository.PjEntryRepository;
import com.bill.repository.PjSubmissionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class PjServiceTest {
    private PjEntryRepository entries;
    private PjSubmissionRepository submissions;
    private Map<String, PjEntry> saved;
    private Map<String, PjSubmission> sent;
    private PjService service;

    @BeforeEach
    void setup() {
        entries = mock(PjEntryRepository.class);
        submissions = mock(PjSubmissionRepository.class);
        saved = new HashMap<>();
        sent = new HashMap<>();
        when(entries.findAll()).thenAnswer(inv -> new ArrayList<>(saved.values()));
        when(submissions.findAll()).thenAnswer(inv -> new ArrayList<>(sent.values()));
        when(entries.save(any())).thenAnswer(inv -> { PjEntry e = inv.getArgument(0); saved.put(e.getMonth(), e); return e; });
        when(submissions.save(any())).thenAnswer(inv -> { PjSubmission s = inv.getArgument(0); sent.put(s.id(), s); return s; });
        doAnswer(inv -> { saved.remove(inv.getArgument(0)); return null; }).when(entries).deleteById(anyString());
        doAnswer(inv -> { sent.remove(inv.getArgument(0)); return null; }).when(submissions).deleteById(anyString());
        at("2026-12-16T15:00:00Z");
    }

    private void at(String instant) {
        service = new PjService(entries, submissions, Clock.fixed(Instant.parse(instant), ZoneId.of("America/Sao_Paulo")));
    }

    private void save(String month) { service.save(month, "18.392,00", "1.460,88", "356,62", "2.885,38", "210,00"); }
    private void quarter(String start) {
        for (int i = 0; i < 3; i++) save(YearMonth.parse(start).plusMonths(i).toString());
    }
    private PjService.Quarter quarterView(String id) {
        return service.page(service.today()).quarters().stream().filter(q -> q.id().equals(id)).findFirst().orElseThrow();
    }

    @Test void calculaLucroDaPlanilhaComCentavosExatos() {
        save("2026-12");
        assertThat(saved.get("2026-12").getProfit()).isEqualByComparingTo("13479.12");
    }

    @Test void substituiMesExistenteSemDuplicarEAceitaLucroNegativo() {
        save("2026-12");
        service.save("2026-12", "100,00", "110,01", "", "", "");
        assertThat(saved).hasSize(1);
        assertThat(saved.get("2026-12").getProfit()).isEqualByComparingTo("-10.01");
    }

    @ParameterizedTest @ValueSource(strings = {"2026-03-01T03:00:00Z", "2026-06-01T03:00:00Z", "2026-09-01T03:00:00Z", "2026-12-01T03:00:00Z"})
    void avisaDesdeOPrimeiroDiaDoUltimoMesDoTrimestre(String instant) {
        at(instant);
        assertThat(service.page(service.today()).pending()).isEqualTo(1);
    }

    @Test void respeitaFusoBrasileiroAntesDaViradaDoMes() {
        at("2026-03-01T02:59:59Z");
        assertThat(service.today()).isEqualTo(YearMonth.of(2026, 2));
        assertThat(service.page(service.today()).pending()).isZero();
    }

    @Test void exigeTresMesesParaMarcarEnvioOuExportar() {
        save("2026-12");
        assertThatThrownBy(() -> service.markSent("2026-10")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.csv("2026-10")).isInstanceOf(IllegalArgumentException.class);
        assertThat(quarterView("2026-10").missing()).containsExactly("out./2026", "nov./2026");
        assertThat(sent).isEmpty();
    }

    @Test void registraEnvioEAlteracoesExigemRevisao() {
        quarter("2026-10");
        service.markSent("2026-10");
        assertThat(quarterView("2026-10").sent()).isTrue();
        assertThat(service.page(service.today()).pending()).isZero();
        service.save("2026-11", "19000", "1460,88", "356,62", "2885,38", "210");
        assertThat(quarterView("2026-10").status()).isEqualTo("Revisar envio");
        assertThat(service.page(service.today()).pending()).isEqualTo(1);
        service.markSent("2026-10");
        assertThat(quarterView("2026-10").sent()).isTrue();
        service.undoSent("2026-10");
        assertThat(quarterView("2026-10").status()).isEqualTo("Envio pendente");
    }

    @Test void excluirMesEnviadoExigeRevisao() {
        quarter("2026-10");
        service.markSent("2026-10");
        service.delete("2026-11");
        assertThat(quarterView("2026-10").sent()).isFalse();
        assertThat(quarterView("2026-10").complete()).isFalse();
        assertThat(quarterView("2026-10").status()).isEqualTo("Revisar envio");
    }

    @Test void mostraDozeMesesSemPerderPendenciasAnterioresETrataViradaDeAno() {
        quarter("2025-10");
        save("2026-12");
        at("2027-01-15T12:00:00Z");
        var page = service.page(service.today());
        assertThat(page.rows()).hasSize(12);
        assertThat(page.rows().getFirst().month()).isEqualTo("2027-01");
        assertThat(page.rows().getLast().month()).isEqualTo("2026-02");
        assertThat(page.revenue()).isEqualByComparingTo("18392.00");
        assertThat(quarterView("2025-10").due()).isTrue();
        assertThat(quarterView("2027-01").due()).isFalse();
        assertThat(service.page(YearMonth.of(2025, 12)).revenue()).isEqualByComparingTo("55176.00");
    }

    @Test void csvContemTresMesesEOTotalExatoSemMarcarEnvio() {
        quarter("2026-10");
        assertThat(service.csv("2026-10")).startsWith("\uFEFFMês;Receita")
                .contains("10/2026;18392,00;1460,88;356,62;2885,38;210,00;13479,12\r\n")
                .contains("11/2026;", "12/2026;").endsWith("Total do lucro;;;;;;40437,36\r\n");
        assertThat(sent).isEmpty();
    }

    @ParameterizedTest @ValueSource(strings = {"2027-01", "2026-13", "2026-1", "1899-12", "errado"})
    void rejeitaMesInvalidoOuFuturo(String month) {
        assertThatThrownBy(() -> save(month)).isInstanceOf(IllegalArgumentException.class);
        assertThat(saved).isEmpty();
    }

    @Test void rejeitaEnvioComIdentificadorForaDoInicioDoTrimestre() {
        assertThatThrownBy(() -> service.markSent("2026-11")).isInstanceOf(IllegalArgumentException.class);
    }
}
