package com.bill.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;

public final class PjMoney {
    private PjMoney() {}

    public static BigDecimal parse(String input, boolean required) {
        String value = input == null ? "" : input.strip();
        if (value.isEmpty() && !required) return new BigDecimal("0.00");
        // Accept Brazilian amounts (1.234,56) and plain decimal amounts (1234.56).
        if (!value.matches("(?:\\d+|\\d{1,3}(?:\\.\\d{3})+)(?:,\\d{1,2})?|\\d+\\.\\d{1,2}")) {
            throw new IllegalArgumentException("Informe valores positivos ou zero, com até duas casas decimais (ex.: 1.234,56).");
        }
        if (value.contains(",") || value.matches("\\d{1,3}(?:\\.\\d{3})+")) {
            value = value.replace(".", "").replace(',', '.');
        }
        BigDecimal amount = new BigDecimal(value).setScale(2, RoundingMode.UNNECESSARY);
        if (amount.compareTo(new BigDecimal("999999999999.99")) > 0) {
            throw new IllegalArgumentException("O valor máximo por campo é R$ 999.999.999.999,99.");
        }
        return amount;
    }

    public static String format(BigDecimal value) {
        return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR")).format(value);
    }

    public static String input(BigDecimal value) { return value.toPlainString().replace('.', ','); }
}
