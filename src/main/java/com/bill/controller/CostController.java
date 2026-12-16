package com.bill.controller;

import com.bill.dto.CategoryCostGroup;
import com.bill.dto.MonthOption;
import com.bill.dto.MonthYear;
import com.bill.model.Cost;
import com.bill.service.CategoryService;
import com.bill.service.CostService;
import com.bill.service.IncomeService;
import com.bill.util.FormatUtils;
import com.bill.util.ReferenceMonthUtils;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Controller
public class CostController {

    private static final String[] MONTH_NAMES = {
            "", "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
            "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"
    };

    private final CostService costService;
    private final CategoryService categoryService;
    private final IncomeService incomeService;

    public CostController(CostService costService, CategoryService categoryService, IncomeService incomeService) {
        this.costService = costService;
        this.categoryService = categoryService;
        this.incomeService = incomeService;
    }

    private int[] defaultReferenceMonthYear() {
        return ReferenceMonthUtils.referenceMonthYearToday();
    }

    @GetMapping("/")
    public String index(Model model) {
        int[] ref = defaultReferenceMonthYear();
        model.addAttribute("defaultRefMonth", FormatUtils.formatRefMonth(ref[1], ref[0]));
        model.addAttribute("categories", categoryService.findAll());
        model.addAttribute("activePage", "index");
        return "index";
    }

    @PostMapping("/costs/add")
    public String addCost(@RequestParam String value,
                          @RequestParam String categoryId,
                          @RequestParam(defaultValue = "") String comment,
                          @RequestParam String refMonth,
                          @RequestParam(defaultValue = "1") int installments) {
        String valueStr = value.replace(",", ".");
        double val;
        try {
            val = Double.parseDouble(valueStr);
        } catch (NumberFormatException e) {
            return "redirect:/";
        }

        int costMonth, costYear;
        try {
            if (!refMonth.matches("\\d{4}-(0[1-9]|1[0-2])")) return "redirect:/";
            String[] parts = refMonth.split("-");
            costYear = Integer.parseInt(parts[0]);
            costMonth = Integer.parseInt(parts[1]);
        } catch (Exception e) {
            return "redirect:/";
        }

        installments = Math.max(1, Math.min(installments, 48));
        if (!Double.isFinite(val) || val <= 0) return "redirect:/";
        try {
            costService.addCostWithInstallments(val, categoryId, comment, costMonth, costYear, installments);
        } catch (IllegalArgumentException ignored) {
            return "redirect:/";
        }

        return "redirect:/";
    }

    @GetMapping("/dashboard")
    public String dashboard(@RequestParam(required = false) Integer month,
                            @RequestParam(required = false) Integer year,
                            Model model) {
        int[] def = defaultReferenceMonthYear();
        int m = month != null ? month : def[0];
        int y = year != null ? year : def[1];
        if (m < 1 || m > 12 || y < 1) { m = def[0]; y = def[1]; }
        final int selectedMonth = m;
        final int selectedYear = y;

        List<CategoryCostGroup> groups = costService.getCostsByCategory(selectedMonth, selectedYear);
        double grandTotal = groups.stream().mapToDouble(CategoryCostGroup::getTotal).sum();

        List<MonthYear> availableMonths = new ArrayList<>(costService.findAvailableMonths());
        Set<MonthYear> availableSet = new HashSet<>(availableMonths);
        var defPair = new MonthYear(def[0], def[1]);
        var currentPair = new MonthYear(selectedMonth, selectedYear);
        if (!availableSet.contains(defPair)) availableMonths.add(defPair);
        if (!availableSet.contains(currentPair)) availableMonths.add(currentPair);
        availableMonths.sort(MonthYear::compareTo);

        List<MonthOption> monthOptions = availableMonths.stream()
                .map(my -> new MonthOption(
                        my.month(), my.year(),
                        MONTH_NAMES[my.month()] + " " + my.year(),
                        my.month() == selectedMonth && my.year() == selectedYear))
                .toList();

        int prevM = selectedMonth == 1 ? 12 : selectedMonth - 1;
        int prevY = selectedMonth == 1 ? selectedYear - 1 : selectedYear;
        int nextM = selectedMonth == 12 ? 1 : selectedMonth + 1;
        int nextY = selectedMonth == 12 ? selectedYear + 1 : selectedYear;

        double incomeValue = incomeService.findByMonthAndYear(selectedMonth, selectedYear)
                .map(inc -> inc.getValue())
                .orElse(0.0);
        double balance = incomeValue - grandTotal;

        model.addAttribute("categories", groups);
        model.addAttribute("grandTotal", grandTotal);
        model.addAttribute("grandTotalFormatted", FormatUtils.formatCurrency(grandTotal));
        model.addAttribute("totalLabel", "Gastos — " + MONTH_NAMES[selectedMonth] + " " + selectedYear);
        model.addAttribute("incomeFormatted", FormatUtils.formatCurrency(incomeValue));
        model.addAttribute("incomeLabel", "Entrada — " + MONTH_NAMES[selectedMonth] + " " + selectedYear);
        model.addAttribute("balanceFormatted", FormatUtils.formatCurrency(balance));
        model.addAttribute("balanceLabel", "Saldo — " + MONTH_NAMES[selectedMonth] + " " + selectedYear);
        model.addAttribute("balancePositive", balance >= 0);
        model.addAttribute("hasIncome", incomeValue > 0);
        model.addAttribute("emptyMessage", "Nenhum custo em " + MONTH_NAMES[selectedMonth] + " " + selectedYear);
        model.addAttribute("monthOptions", monthOptions);
        model.addAttribute("prevMonth", prevM);
        model.addAttribute("prevYear", prevY);
        model.addAttribute("nextMonth", nextM);
        model.addAttribute("nextYear", nextY);
        model.addAttribute("activePage", "dashboard");

        return "dashboard";
    }

    @GetMapping("/costs/{id}/edit")
    public String editPage(@PathVariable String id, Model model) {
        var costOpt = costService.findById(id);
        if (costOpt.isEmpty()) return "redirect:/dashboard";

        Cost cost = costOpt.get();
        model.addAttribute("cost", cost);
        model.addAttribute("categories", categoryService.findAll());
        model.addAttribute("refMonthValue", FormatUtils.formatRefMonth(cost.getYear(), cost.getMonth()));
        model.addAttribute("costValueFormatted", FormatUtils.formatInputValue(cost.getValue()));
        model.addAttribute("activePage", "dashboard");

        return "edit";
    }

    @PostMapping("/costs/{id}/edit")
    public String editCost(@PathVariable String id,
                           @RequestParam String value,
                           @RequestParam String categoryId,
                           @RequestParam(defaultValue = "") String comment,
                           @RequestParam(defaultValue = "") String refMonth) {
        int[] ref = defaultReferenceMonthYear();
        int cm = ref[0], cy = ref[1];

        if (!refMonth.isBlank()) {
            try {
                if (!refMonth.matches("\\d{4}-(0[1-9]|1[0-2])")) throw new IllegalArgumentException("Mês inválido");
                String[] parts = refMonth.split("-");
                cy = Integer.parseInt(parts[0]);
                cm = Integer.parseInt(parts[1]);
            } catch (RuntimeException ignored) { return "redirect:/dashboard"; }
        }

        final int costMonth = cm;
        final int costYear = cy;

        String valueStr = value.replace(",", ".");
        try {
            double val = Double.parseDouble(valueStr);
            if (!Double.isFinite(val) || val <= 0 || categoryId.isBlank()) return "redirect:/dashboard";
            costService.findById(id).ifPresent(cost -> {
                cost.setValue(val);
                cost.setCategoryId(categoryId);
                cost.setComment(comment);
                cost.setMonth(costMonth);
                cost.setYear(costYear);
                costService.save(cost);
            });
        } catch (NumberFormatException ignored) {}

        return "redirect:/dashboard?month=" + costMonth + "&year=" + costYear;
    }

    @PostMapping("/costs/{id}/delete")
    public String deleteCost(@PathVariable String id) {
        costService.deleteById(id);
        return "redirect:/dashboard";
    }

    @PostMapping("/costs/{id}/delete-future")
    public String deleteFutureInstallments(@PathVariable String id) {
        costService.deleteFutureInstallments(id);
        return "redirect:/dashboard";
    }
}
