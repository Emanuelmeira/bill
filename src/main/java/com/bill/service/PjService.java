package com.bill.service;

import com.bill.model.PjEntry;
import com.bill.model.PjSubmission;
import com.bill.repository.PjEntryRepository;
import com.bill.repository.PjSubmissionRepository;
import com.bill.util.PjMoney;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.util.DigestUtils;

@Service
public class PjService {
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter MONTH_LABEL = DateTimeFormatter.ofPattern("MMM/yyyy", PT_BR);
    private final PjEntryRepository entries;
    private final PjSubmissionRepository submissions;
    private final Clock clock;

    @Autowired
    public PjService(PjEntryRepository entries, PjSubmissionRepository submissions) {
        this(entries, submissions, Clock.system(ZoneId.of("America/Sao_Paulo")));
    }

    PjService(PjEntryRepository entries, PjSubmissionRepository submissions, Clock clock) {
        this.entries = entries;
        this.submissions = submissions;
        this.clock = clock;
    }

    public YearMonth today() { return YearMonth.now(clock); }

    public YearMonth parseMonth(String value) {
        try {
            if (value == null || !value.matches("\\d{4}-(0[1-9]|1[0-2])")) throw new IllegalArgumentException();
            YearMonth month = YearMonth.parse(value);
            if (month.getYear() < 1900 || month.isAfter(today())) throw new IllegalArgumentException();
            return month;
        } catch (IllegalArgumentException | java.time.DateTimeException e) {
            throw new IllegalArgumentException("Escolha um mês válido entre janeiro de 1900 e o mês atual.");
        }
    }

    public Optional<PjEntry> find(String month) { return entries.findById(parseMonth(month).toString()); }

    public void save(String month, String revenue, String tax, String inss, String proLabore, String accounting) {
        entries.save(new PjEntry(parseMonth(month).toString(), PjMoney.parse(revenue, true),
                PjMoney.parse(tax, false), PjMoney.parse(inss, false), PjMoney.parse(proLabore, false),
                PjMoney.parse(accounting, false)));
    }

    public void delete(String month) { entries.deleteById(parseMonth(month).toString()); }

    public Page page(YearMonth end) {
        Map<String, PjEntry> all = entries.findAll().stream().collect(Collectors.toMap(PjEntry::getMonth, e -> e));
        Map<String, PjSubmission> sent = submissions.findAll().stream().collect(Collectors.toMap(PjSubmission::id, s -> s));
        List<Row> rows = IntStream.range(0, 12).mapToObj(i -> {
            YearMonth month = end.minusMonths(i);
            Quarter quarter = quarter(quarterStart(month), all, sent);
            PjEntry entry = all.get(month.toString());
            return new Row(month.toString(), month.format(MONTH_LABEL), entry,
                    entry == null ? "Sem lançamento" : quarter.status(), entry != null && quarter.sent());
        }).toList();
        BigDecimal revenue = rows.stream().filter(r -> r.entry() != null).map(r -> r.entry().getRevenue()).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal profit = rows.stream().filter(r -> r.entry() != null).map(r -> r.entry().getProfit()).reduce(BigDecimal.ZERO, BigDecimal::add);

        YearMonth currentQuarter = quarterStart(today());
        YearMonth first = all.keySet().stream().map(YearMonth::parse).min(Comparator.naturalOrder()).orElse(today());
        List<Quarter> quarters = new ArrayList<>();
        for (YearMonth start = currentQuarter; !start.isBefore(quarterStart(first)); start = start.minusMonths(3)) {
            Quarter quarter = quarter(start, all, sent);
            // Keep every unresolved quarter, even when its months leave the table.
            if (!quarter.sent() || !start.isBefore(currentQuarter.minusMonths(9))) quarters.add(quarter);
        }
        return new Page(rows, quarters, revenue, revenue.subtract(profit), profit,
                quarters.stream().filter(q -> q.due() && !q.sent()).count());
    }

    public void markSent(String id) {
        YearMonth start = parseQuarter(id);
        Map<String, PjEntry> all = entries.findAll().stream().collect(Collectors.toMap(PjEntry::getMonth, e -> e));
        Quarter quarter = quarter(start, all, Map.of());
        if (!quarter.due() || !quarter.complete()) {
            throw new IllegalArgumentException("Registre os três meses e aguarde o último mês do trimestre para marcar o envio.");
        }
        submissions.save(new PjSubmission(id, fingerprint(start, all), clock.instant()));
    }

    public void undoSent(String id) { submissions.deleteById(parseQuarter(id).toString()); }

    public String csv(String id) {
        YearMonth start = parseQuarter(id);
        Map<String, PjEntry> all = entries.findAll().stream().collect(Collectors.toMap(PjEntry::getMonth, e -> e));
        if (!quarter(start, all, Map.of()).complete()) throw new IllegalArgumentException("Registre os três meses antes de baixar o resumo.");
        StringBuilder csv = new StringBuilder("\uFEFFMês;Receita;Imposto;INSS;Pró-labore;Contabilidade;Lucro\r\n");
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < 3; i++) {
            PjEntry entry = all.get(start.plusMonths(i).toString());
            csv.append(start.plusMonths(i).format(DateTimeFormatter.ofPattern("MM/yyyy")));
            for (BigDecimal amount : amounts(entry)) csv.append(';').append(PjMoney.input(amount));
            csv.append("\r\n");
            total = total.add(entry.getProfit());
        }
        return csv.append("Total do lucro;;;;;;").append(PjMoney.input(total)).append("\r\n").toString();
    }

    private YearMonth parseQuarter(String id) {
        YearMonth start = parseMonth(id);
        if (!quarterStart(start).equals(start)) throw new IllegalArgumentException("Trimestre inválido.");
        return start;
    }

    private YearMonth quarterStart(YearMonth month) {
        return YearMonth.of(month.getYear(), ((month.getMonthValue() - 1) / 3) * 3 + 1);
    }

    private Quarter quarter(YearMonth start, Map<String, PjEntry> all, Map<String, PjSubmission> submissions) {
        List<String> missing = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < 3; i++) {
            YearMonth month = start.plusMonths(i);
            PjEntry entry = all.get(month.toString());
            if (entry == null) missing.add(month.format(MONTH_LABEL));
            else total = total.add(entry.getProfit());
        }
        PjSubmission submission = submissions.get(start.toString());
        boolean sent = submission != null && missing.isEmpty() && submission.fingerprint().equals(fingerprint(start, all));
        boolean due = !today().isBefore(start.plusMonths(2));
        String status = sent ? "Enviado" : submission != null ? "Revisar envio" : due ? "Envio pendente" : "Em andamento";
        String date = sent ? DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm").withZone(clock.getZone()).format(submission.sentAt()) : "";
        return new Quarter(start.toString(), start.format(MONTH_LABEL) + " – " + start.plusMonths(2).format(MONTH_LABEL),
                start.plusMonths(2).format(MONTH_LABEL), total, missing, due, sent, status, date);
    }

    private List<BigDecimal> amounts(PjEntry e) {
        return List.of(e.getRevenue(), e.getTax(), e.getInss(), e.getProLabore(), e.getAccounting(), e.getProfit());
    }

    private String fingerprint(YearMonth start, Map<String, PjEntry> all) {
        StringBuilder values = new StringBuilder(start.toString());
        for (int i = 0; i < 3; i++) {
            PjEntry entry = all.get(start.plusMonths(i).toString());
            values.append('|').append(entry == null ? "missing" : amounts(entry).stream()
                    .map(v -> v.stripTrailingZeros().toPlainString()).collect(Collectors.joining(";")));
        }
        // A change detector for the submitted values, not a security credential.
        return DigestUtils.md5DigestAsHex(values.toString().getBytes(StandardCharsets.UTF_8));
    }

    public record Row(String month, String label, PjEntry entry, String status, boolean sent) {}
    public record Quarter(String id, String label, String dueMonth, BigDecimal total, List<String> missing,
                          boolean due, boolean sent, String status, String sentAt) {
        public boolean complete() { return missing.isEmpty(); }
    }
    public record Page(List<Row> rows, List<Quarter> quarters, BigDecimal revenue, BigDecimal deductions,
                       BigDecimal profit, long pending) {}
}
