package com.bill.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.*;

class PjMoneyTest {
    @ParameterizedTest @ValueSource(strings = {"1.234,56", "1234,56", "1234.56", " 1234,56 "})
    void interpretaFormatosSemPerderCentavos(String value) {
        assertThat(PjMoney.parse(value, true)).isEqualByComparingTo("1234.56");
    }

    @Test void aceitaMilharesEZeroENaoExigeDescontos() {
        assertThat(PjMoney.parse("1.234", true)).isEqualByComparingTo("1234.00");
        assertThat(PjMoney.parse("0", true)).isEqualByComparingTo("0.00");
        assertThat(PjMoney.parse("", false)).isEqualByComparingTo("0.00");
        assertThat(PjMoney.parse(null, false)).isEqualByComparingTo("0.00");
    }

    @ParameterizedTest @ValueSource(strings = {"", "-1", "NaN", "Infinity", "1e3", "12,345", "1,234.56", "12.34.56", "1000000000000", "R$ 10"})
    void rejeitaValoresInvalidos(String value) {
        assertThatThrownBy(() -> PjMoney.parse(value, true)).isInstanceOf(IllegalArgumentException.class);
    }
}
