package com.bill.controller;

import com.bill.service.CategoryService;
import com.bill.service.CostService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class RemoteMcpController {
    private static final String PROTOCOL_VERSION = "2025-03-26";
    private final ObjectMapper mapper;
    private final CategoryService categories;
    private final CostService costs;
    private final String token;

    public RemoteMcpController(ObjectMapper mapper, CategoryService categories, CostService costs,
                               @Value("${bill.mcp.token:}") String token) {
        this.mapper = mapper;
        this.categories = categories;
        this.costs = costs;
        this.token = token;
    }

    @PostMapping(value = "/mcp", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> handle(@RequestHeader(value = "Authorization", required = false) String authorization,
                                    @RequestBody JsonNode request) {
        if (!authorized(authorization)) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        JsonNode id = request.get("id");
        String method = request.path("method").asText("");
        if (id == null) return ResponseEntity.accepted().build();

        ObjectNode result = mapper.createObjectNode();
        try {
            switch (method) {
                case "initialize" -> {
                    result.put("protocolVersion", PROTOCOL_VERSION);
                    result.set("capabilities", mapper.createObjectNode().set("tools", mapper.createObjectNode()));
                    ObjectNode info = mapper.createObjectNode();
                    info.put("name", "bill");
                    info.put("version", "1.0.0");
                    result.set("serverInfo", info);
                }
                case "ping" -> { }
                case "tools/list" -> result.set("tools", tools());
                case "tools/call" -> result = call(request.path("params"));
                default -> { return error(id, -32601, "Method not found"); }
            }
            ObjectNode response = mapper.createObjectNode();
            response.put("jsonrpc", "2.0");
            response.set("id", id);
            response.set("result", result);
            return ResponseEntity.ok().header("MCP-Protocol-Version", PROTOCOL_VERSION).body(response);
        } catch (IllegalArgumentException ex) {
            return error(id, -32602, ex.getMessage());
        } catch (Exception ex) {
            return error(id, -32000, "Bill não conseguiu concluir a operação.");
        }
    }

    private ObjectNode call(JsonNode params) {
        String name = params.path("name").asText("");
        JsonNode args = params.path("arguments");
        Object value;
        if ("listar_categorias".equals(name)) {
            value = categories.findAll().stream().map(c -> Map.of("id", c.getId(), "name", c.getName())).toList();
        } else if ("listar_custos_categoria".equals(name)) {
            String category = args.path("categoria").asText("").trim();
            if (category.isBlank()) throw new IllegalArgumentException("A categoria é obrigatória.");
            var target = categories.findAll().stream().filter(c -> category.equals(c.getId()) || category.equalsIgnoreCase(c.getName()))
                    .findFirst().orElseThrow(() -> new IllegalArgumentException("Categoria não encontrada."));
            var reference = com.bill.util.ReferenceMonthUtils.referenceMonthYearToday();
            var current = java.time.YearMonth.of(reference[1], reference[0]);
            var entries = costs.findByCategoryAndMonth(target.getId(), current.getMonthValue(), current.getYear());
            var items = entries.stream().map(c -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", c.getId()); item.put("valor", c.getValue());
                item.put("comentario", c.getComment());
                return item;
            }).toList();
            value = Map.of("categoria", target.getName(), "mes", current.getMonthValue(), "ano", current.getYear(),
                    "total", entries.stream().mapToDouble(c -> c.getValue()).sum(), "lancamentos", items);
        } else if ("lancar_despesa".equals(name)) {
            Double amount = args.hasNonNull("valor") ? args.get("valor").asDouble() : null;
            if (amount == null || !Double.isFinite(amount) || amount <= 0) throw new IllegalArgumentException("O valor deve ser positivo.");
            String category = args.path("categoria").asText("");
            var target = categories.findAll().stream().filter(c -> c.getId().equals(category) || c.getName().equalsIgnoreCase(category))
                    .findFirst().orElseThrow(() -> new IllegalArgumentException("Categoria não encontrada."));
            var ref = com.bill.util.ReferenceMonthUtils.referenceMonthYearToday();
            int month = args.hasNonNull("mes") ? args.get("mes").asInt() : ref[0];
            int year = args.hasNonNull("ano") ? args.get("ano").asInt() : ref[1];
            int installments = args.hasNonNull("parcelas") ? args.get("parcelas").asInt() : 1;
            try {
                java.time.YearMonth.of(year, month);
            } catch (RuntimeException ex) {
                throw new IllegalArgumentException("Mês ou ano inválido.");
            }
            if (installments < 1 || installments > 48) {
                throw new IllegalArgumentException("Parcelas deve ser de 1 a 48.");
            }
            String comment = args.path("comentario").asText("");
            costs.addCostWithInstallments(amount, target.getId(), comment, month, year, installments);
            Map<String, Object> saved = new LinkedHashMap<>();
            saved.put("status", "created"); saved.put("value", amount); saved.put("category", target.getName());
            saved.put("month", month); saved.put("year", year); saved.put("installments", installments);
            value = saved;
        } else {
            throw new IllegalArgumentException("Ferramenta desconhecida.");
        }
        ObjectNode result = mapper.createObjectNode();
        result.putArray("content").addObject().put("type", "text").put("text", toJson(value));
        return result;
    }

    private com.fasterxml.jackson.databind.node.ArrayNode tools() {
        var array = mapper.createArrayNode();
        ObjectNode list = mapper.createObjectNode();
        list.put("name", "listar_categorias");
        list.put("description", "Lista as categorias disponíveis para lançar uma despesa no Bill.");
        list.set("inputSchema", schema(Map.of(), new String[0]));
        array.add(list);
        ObjectNode add = mapper.createObjectNode();
        add.put("name", "lancar_despesa");
        add.put("description", "Registra uma despesa no Bill. Consulte as categorias primeiro. Sem mês e ano, usa a referência mensal padrão do Bill. Esclareça valores ou categorias ambíguas antes de lançar.");
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("valor", Map.of("type", "number", "exclusiveMinimum", 0));
        properties.put("categoria", Map.of("type", "string"));
        properties.put("comentario", Map.of("type", "string"));
        properties.put("mes", Map.of("type", "integer", "minimum", 1, "maximum", 12));
        properties.put("ano", Map.of("type", "integer", "minimum", 1));
        properties.put("parcelas", Map.of("type", "integer", "minimum", 1, "maximum", 48));
        add.set("inputSchema", schema(properties, new String[]{"valor", "categoria"}));
        array.add(add);
        ObjectNode listCosts = mapper.createObjectNode();
        listCosts.put("name", "listar_custos_categoria");
        listCosts.put("description", "Lista os lançamentos de uma categoria no mês de referência vigente do Bill, com corte no dia 12, e o total. Informe o nome ou ID da categoria.");
        listCosts.set("inputSchema", schema(Map.of("categoria", Map.of("type", "string")), new String[]{"categoria"}));
        array.add(listCosts);
        return array;
    }

    private ObjectNode schema(Map<String, Object> properties, String[] required) {
        ObjectNode schema = mapper.createObjectNode();
        schema.put("type", "object");
        schema.set("properties", mapper.valueToTree(properties));
        schema.set("required", mapper.valueToTree(required));
        return schema;
    }

    private String toJson(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (Exception ex) { throw new IllegalStateException(ex); }
    }

    private boolean authorized(String authorization) {
        return !token.isBlank() && authorization != null && authorization.startsWith("Bearer ") &&
                MessageDigest.isEqual(token.getBytes(), authorization.substring(7).getBytes());
    }

    private ResponseEntity<ObjectNode> error(JsonNode id, int code, String message) {
        ObjectNode response = mapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        response.set("id", id);
        response.putObject("error").put("code", code).put("message", message);
        return ResponseEntity.ok().header("MCP-Protocol-Version", PROTOCOL_VERSION).body(response);
    }
}
