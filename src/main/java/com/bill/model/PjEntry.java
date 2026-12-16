package com.bill.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;

@Document("pj_entries")
public class PjEntry {
    // The month is the ID, so MongoDB also guarantees one entry per month.
    @Id private String month;
    @Field(targetType = FieldType.DECIMAL128) private BigDecimal revenue;
    @Field(targetType = FieldType.DECIMAL128) private BigDecimal tax;
    @Field(targetType = FieldType.DECIMAL128) private BigDecimal inss;
    @Field(targetType = FieldType.DECIMAL128) private BigDecimal proLabore;
    @Field(targetType = FieldType.DECIMAL128) private BigDecimal accounting;

    public PjEntry() {}

    public PjEntry(String month, BigDecimal revenue, BigDecimal tax, BigDecimal inss,
                   BigDecimal proLabore, BigDecimal accounting) {
        this.month = month;
        this.revenue = revenue;
        this.tax = tax;
        this.inss = inss;
        this.proLabore = proLabore;
        this.accounting = accounting;
    }

    public String getMonth() { return month; }
    public BigDecimal getRevenue() { return revenue; }
    public BigDecimal getTax() { return tax; }
    public BigDecimal getInss() { return inss; }
    public BigDecimal getProLabore() { return proLabore; }
    public BigDecimal getAccounting() { return accounting; }
    public BigDecimal getProfit() { return revenue.subtract(tax).subtract(inss).subtract(proLabore).subtract(accounting); }
}
