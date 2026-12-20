package com.bill.controller;

import com.bill.config.SecurityConfig;
import com.bill.model.Category;
import com.bill.service.CategoryService;
import com.bill.service.CostService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(value = RemoteMcpController.class, properties = "bill.mcp.token=secret-token")
@Import(SecurityConfig.class)
class RemoteMcpControllerTest {
    @Autowired MockMvc mvc;
    @MockBean CategoryService categories;
    @MockBean CostService costs;

    @Test
    void remoteMcpRequiresBearerAuthentication() throws Exception {
        mvc.perform(post("/mcp").contentType("application/json")
                .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void remoteMcpListsToolsAndCategories() throws Exception {
        Category transport = new Category("Transporte", "#000", "car");
        transport.setId("transport-id");
        when(categories.findAll()).thenReturn(List.of(transport));
        mvc.perform(post("/mcp").header("Authorization", "Bearer secret-token")
                        .contentType("application/json")
                        .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.tools[1].name").value("lancar_despesa"));
        mvc.perform(post("/mcp").header("Authorization", "Bearer secret-token")
                        .contentType("application/json")
                        .content("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\",\"params\":{\"name\":\"listar_categorias\",\"arguments\":{}}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.content[0].text").value(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("transport-id"),
                        org.hamcrest.Matchers.containsString("Transporte"))));
    }

    @Test
    void remoteMcpListsCategoryCostsForCurrentCalendarMonth() throws Exception {
        Category category = new Category("Custo extra", "#000", "car");
        category.setId("extra-id");
        when(categories.findAll()).thenReturn(List.of(category));
        var reference = com.bill.util.ReferenceMonthUtils.referenceMonthYearToday();
        var current = java.time.YearMonth.of(reference[1], reference[0]);
        var cost = new com.bill.model.Cost();
        cost.setValue(12.5);
        cost.setComment("Teste");
        when(costs.findByCategoryAndMonth("extra-id", current.getMonthValue(), current.getYear())).thenReturn(List.of(cost));
        mvc.perform(post("/mcp").header("Authorization", "Bearer secret-token")
                .contentType("application/json")
                .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":{\"name\":\"listar_custos_categoria\",\"arguments\":{\"categoria\":\"Custo extra\"}}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.content[0].text").value(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("\"total\":12.5"),
                        org.hamcrest.Matchers.containsString("Teste"))));
        verify(costs).findByCategoryAndMonth("extra-id", current.getMonthValue(), current.getYear());
    }

    @Test
    void remoteMcpRejectsInvalidReferenceMonthAndInstallments() throws Exception {
        Category transport = new Category("Transporte", "#000", "car");
        transport.setId("transport-id");
        when(categories.findAll()).thenReturn(List.of(transport));
        String invalidMonth = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":{\"name\":\"lancar_despesa\",\"arguments\":{\"valor\":5,\"categoria\":\"Transporte\",\"mes\":13}}}";
        String invalidInstallments = "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\",\"params\":{\"name\":\"lancar_despesa\",\"arguments\":{\"valor\":5,\"categoria\":\"Transporte\",\"parcelas\":49}}}";

        mvc.perform(post("/mcp").header("Authorization", "Bearer secret-token")
                        .contentType("application/json").content(invalidMonth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.error.code").value(-32602));
        mvc.perform(post("/mcp").header("Authorization", "Bearer secret-token")
                        .contentType("application/json").content(invalidInstallments))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.error.code").value(-32602));
        verifyNoInteractions(costs);
    }

    @Test
    void remoteMcpRecordsValidExpense() throws Exception {
        Category transport = new Category("Transporte", "#000", "car");
        transport.setId("transport-id");
        when(categories.findAll()).thenReturn(List.of(transport));
        String request = "{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/call\",\"params\":{\"name\":\"lancar_despesa\",\"arguments\":{\"valor\":5,\"categoria\":\"Transporte\",\"comentario\":\"ônibus\"}}}";

        mvc.perform(post("/mcp").header("Authorization", "Bearer secret-token")
                        .contentType("application/json").content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.content[0].text").value(org.hamcrest.Matchers.containsString("\"status\":\"created\"")))
                .andExpect(jsonPath("$.result.content[0].text").value(org.hamcrest.Matchers.containsString("Transporte")));
        verify(costs).addCostWithInstallments(eq(5.0), eq("transport-id"), eq("ônibus"), anyInt(), anyInt(), eq(1));
    }
}
