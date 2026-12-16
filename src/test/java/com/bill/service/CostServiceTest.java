package com.bill.service;

import com.bill.model.Cost;
import com.bill.repository.CostRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class CostServiceTest {

    private CostRepository repository;
    private CostService service;

    @BeforeEach
    void setUp() {
        repository = mock(CostRepository.class);
        service = new CostService(repository, mock(CategoryService.class));
    }

    @Test
    void criaParcelasAvancandoAnoECompartilhandoGrupo() {
        service.addCostWithInstallments(99.9, "cat-1", "Compra", 11, 2026, 3);

        ArgumentCaptor<List<Cost>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        List<Cost> costs = captor.getValue();
        assertThat(costs).extracting(Cost::getMonth).containsExactly(11, 12, 1);
        assertThat(costs).extracting(Cost::getYear).containsExactly(2026, 2026, 2027);
        assertThat(costs).extracting(Cost::getComment)
                .containsExactly("Compra (1/3)", "Compra (2/3)", "Compra (3/3)");
        assertThat(costs).extracting(Cost::getGroupId).doesNotContainNull().containsOnly(costs.getFirst().getGroupId());
    }

    @Test
    void rejeitaValorNaoPositivo() {
        assertThatThrownBy(() -> service.addCostWithInstallments(0, "cat-1", "", 1, 2026, 1))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void rejeitaMesOuQuantidadeDeParcelasForaDoLimite() {
        assertThatThrownBy(() -> service.addCostWithInstallments(10, "cat-1", "", 13, 2026, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.addCostWithInstallments(10, "cat-1", "", 1, 2026, 49))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void excluiSomenteParcelasPosterioresASelecionada() {
        Cost selected = cost("g1", 12, 2026);
        Cost earlier = cost("g1", 11, 2026);
        Cost later = cost("g1", 1, 2027);
        when(repository.findById("selected")).thenReturn(Optional.of(selected));
        when(repository.findByGroupId("g1")).thenReturn(List.of(earlier, selected, later));

        assertThat(service.deleteFutureInstallments("selected")).isEqualTo(1);
        verify(repository).deleteAll(List.of(later));
    }

    @Test
    void parcelaUnicaNaoCriaGrupo() {
        service.addCostWithInstallments(12, "cat-1", "", 2, 2026, 1);
        ArgumentCaptor<List<Cost>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        assertThat(captor.getValue()).singleElement().extracting(Cost::getGroupId).isNull();
    }

    private Cost cost(String group, int month, int year) {
        Cost cost = new Cost();
        cost.setGroupId(group);
        cost.setMonth(month);
        cost.setYear(year);
        return cost;
    }
}
