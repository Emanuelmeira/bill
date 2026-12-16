package com.bill.controller;

import com.bill.model.PjEntry;
import com.bill.service.PjService;
import com.bill.util.PjMoney;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.time.YearMonth;

@Controller
@RequestMapping("/pj")
public class PjController {
    private final PjService service;

    public PjController(PjService service) { this.service = service; }

    @GetMapping
    public String page(@RequestParam(required = false) String month,
                       @RequestParam(required = false) String end, Model model) {
        YearMonth selected = service.today();
        YearMonth endMonth = service.today();
        try {
            if (month != null) selected = service.parseMonth(month);
            if (end != null) endMonth = service.parseMonth(end);
        } catch (IllegalArgumentException e) { model.addAttribute("error", e.getMessage()); }
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", service.find(selected.toString()).map(Form::from).orElse(Form.empty(selected.toString())));
        }
        model.addAttribute("page", service.page(endMonth));
        model.addAttribute("endMonth", endMonth.toString());
        model.addAttribute("currentMonth", service.today().toString());
        model.addAttribute("activePage", "pj");
        return "pj";
    }

    @PostMapping("/save")
    public String save(@ModelAttribute Form form, RedirectAttributes redirect) {
        try {
            service.save(form.month(), form.revenue(), form.tax(), form.inss(), form.proLabore(), form.accounting());
            redirect.addFlashAttribute("success", "Lançamento salvo. O lucro e a situação do trimestre foram atualizados.");
            redirect.addAttribute("month", form.month());
            if (YearMonth.parse(form.month()).isBefore(service.today().minusMonths(11))) {
                redirect.addAttribute("end", form.month());
            }
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            redirect.addFlashAttribute("form", form);
        }
        return "redirect:/pj";
    }

    @PostMapping("/{month}/delete")
    public String delete(@PathVariable String month, RedirectAttributes redirect) {
        try {
            service.delete(month);
            redirect.addFlashAttribute("success", "Lançamento excluído. Confira a situação do trimestre.");
        } catch (IllegalArgumentException e) { redirect.addFlashAttribute("error", e.getMessage()); }
        return "redirect:/pj";
    }

    @PostMapping("/quarters/{id}/sent")
    public String sent(@PathVariable String id, RedirectAttributes redirect) {
        try {
            service.markSent(id);
            redirect.addFlashAttribute("success", "Trimestre marcado como enviado à contadora.");
        } catch (IllegalArgumentException e) { redirect.addFlashAttribute("error", e.getMessage()); }
        return "redirect:/pj";
    }

    @PostMapping("/quarters/{id}/undo")
    public String undo(@PathVariable String id, RedirectAttributes redirect) {
        try {
            service.undoSent(id);
            redirect.addFlashAttribute("success", "Marcação de envio desfeita.");
        } catch (IllegalArgumentException e) { redirect.addFlashAttribute("error", e.getMessage()); }
        return "redirect:/pj";
    }

    @GetMapping("/quarters/{id}/csv")
    public ResponseEntity<byte[]> csv(@PathVariable String id) {
        try {
            byte[] data = service.csv(id).getBytes(StandardCharsets.UTF_8);
            return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=lucro-pj-" + id + ".csv").body(data);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().contentType(MediaType.parseMediaType("text/plain;charset=UTF-8"))
                    .body(e.getMessage().getBytes(StandardCharsets.UTF_8));
        }
    }

    public record Form(String month, String revenue, String tax, String inss, String proLabore, String accounting) {
        public static Form empty(String month) { return new Form(month, "", "", "", "", ""); }
        public static Form from(PjEntry entry) {
            return new Form(entry.getMonth(), PjMoney.input(entry.getRevenue()), PjMoney.input(entry.getTax()),
                    PjMoney.input(entry.getInss()), PjMoney.input(entry.getProLabore()), PjMoney.input(entry.getAccounting()));
        }
    }
}
