package com.bill.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/incomes")
public class IncomeController {
    @GetMapping
    public String list() { return "redirect:/pj"; }
}
