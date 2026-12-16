package com.bill.service;

import com.bill.model.Income;
import com.bill.repository.PjEntryRepository;
import org.springframework.stereotype.Service;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

@Service
public class IncomeService {
    private final PjEntryRepository entries;

    public IncomeService(PjEntryRepository entries) { this.entries = entries; }

    public List<Income> findAll() {
        return entries.findAll().stream().map(entry -> {
            YearMonth month = YearMonth.parse(entry.getMonth());
            Income income = new Income();
            income.setId(entry.getMonth());
            income.setMonth(month.getMonthValue());
            income.setYear(month.getYear());
            income.setValue(entry.getProLabore().add(entry.getProfit()).doubleValue());
            return income;
        }).toList();
    }

    public Optional<Income> findByMonthAndYear(int month, int year) {
        return entries.findById(YearMonth.of(year, month).toString()).map(entry -> {
            Income income = new Income();
            income.setMonth(month);
            income.setYear(year);
            income.setValue(entry.getProLabore().add(entry.getProfit()).doubleValue());
            return income;
        });
    }
}
