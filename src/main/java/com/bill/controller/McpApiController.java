package com.bill.controller;

import com.bill.model.Category;
import com.bill.model.Cost;
import com.bill.service.CategoryService;
import com.bill.service.CostService;
import com.bill.util.ReferenceMonthUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.MessageDigest;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/mcp")
public class McpApiController {
    private final CategoryService categories;
    private final CostService costs;
    private final String token;

    public McpApiController(CategoryService categories, CostService costs,
                            @Value("${bill.mcp.token:}") String token) {
        this.categories = categories;
        this.costs = costs;
        this.token = token;
    }

    private void authorize(String authorization) {
        if (token.isBlank() || authorization == null || !authorization.startsWith("Bearer ") ||
                !MessageDigest.isEqual(token.getBytes(), authorization.substring(7).getBytes())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleApiError(ResponseStatusException exception) {
        String message = exception.getReason() == null ? "Requisição não autorizada." : exception.getReason();
        return ResponseEntity.status(exception.getStatusCode()).body(Map.of("error", message));
    }

    @GetMapping("/categories")
    public List<Map<String, String>> categories(@RequestHeader(value="Authorization", required=false) String auth) {
        authorize(auth);
        return categories.findAll().stream().map(c -> Map.of("id", c.getId(), "name", c.getName())).toList();
    }

    @PostMapping("/costs")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> add(@RequestHeader(value="Authorization", required=false) String auth,
                                   @RequestBody AddCost request) {
        authorize(auth);
        if (request.value == null || !Double.isFinite(request.value) || request.value <= 0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O valor deve ser positivo.");
        Category category = categories.findAll().stream()
                .filter(c -> c.getId().equals(request.categoryId) || c.getName().equalsIgnoreCase(request.categoryId))
                .findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Categoria não encontrada."));
        int[] ref = ReferenceMonthUtils.referenceMonthYearToday();
        int month = request.month == null ? ref[0] : request.month;
        int year = request.year == null ? ref[1] : request.year;
        try { YearMonth.of(year, month); } catch (RuntimeException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mês ou ano inválido.");
        }
        int installments = request.installments == null ? 1 : request.installments;
        if (installments < 1 || installments > 48) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Parcelas deve ser de 1 a 48.");
        costs.addCostWithInstallments(request.value, category.getId(), request.comment, month, year, installments);
        return Map.of("status", "created", "value", request.value, "category", category.getName(),
                "month", month, "year", year, "installments", installments);
    }

    public static class AddCost {
        public Double value;
        public String categoryId;
        public String comment = "";
        public Integer month;
        public Integer year;
        public Integer installments = 1;
    }
}
