package com.bill.service;

import com.bill.model.PjEntry;
import com.bill.repository.PjEntryRepository;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class IncomeServiceTest {
    @Test void entradaUsaProLaboreMaisLucroDoMesmoMes() {
        var repository = mock(PjEntryRepository.class);
        var entry = new PjEntry("2026-12", new BigDecimal("18392"), new BigDecimal("1460.88"),
                new BigDecimal("356.62"), new BigDecimal("2885.38"), new BigDecimal("210"));
        when(repository.findById("2026-12")).thenReturn(Optional.of(entry));
        var income = new IncomeService(repository).findByMonthAndYear(12, 2026).orElseThrow();
        assertThat(income.getValue()).isEqualTo(16364.50);
        assertThat(income.getMonth()).isEqualTo(12);
        assertThat(income.getYear()).isEqualTo(2026);
    }
}
