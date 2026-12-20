package com.bill.controller;

import com.bill.model.Category;
import com.bill.service.CategoryService;
import com.bill.service.CostService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.beans.factory.annotation.Autowired;
import com.bill.config.SecurityConfig;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class McpApiControllerTest {
    private final CategoryService categories = mock(CategoryService.class);
    private final CostService costs = mock(CostService.class);
    private final McpApiController controller = new McpApiController(categories, costs, "secret-token");

    @Test
    void categoriesRequireBearerToken() {
        assertThrows(ResponseStatusException.class, () -> controller.categories("Bearer wrong"));
        Category transport = new Category("Transporte", "#000", "car");
        transport.setId("transport-id");
        when(categories.findAll()).thenReturn(List.of(transport));
        assertEquals("Transporte", controller.categories("Bearer secret-token").getFirst().get("name"));
    }

    @Test
    void costLaunchResolvesCategoryAndCallsExistingService() {
        Category transport = new Category("Transporte", "#000", "car");
        transport.setId("transport-id");
        when(categories.findAll()).thenReturn(List.of(transport));
        var request = new McpApiController.AddCost();
        request.value = 5.0;
        request.categoryId = "Transporte";
        request.comment = "ônibus";

        var response = controller.add("Bearer secret-token", request);

        assertEquals("created", response.get("status"));
        verify(costs).addCostWithInstallments(eq(5.0), eq("transport-id"), eq("ônibus"), anyInt(), anyInt(), eq(1));
    }

    @Test
    void costLaunchRejectsInvalidValueAndUnknownCategory() {
        var request = new McpApiController.AddCost();
        request.value = 0.0;
        request.categoryId = "Transporte";
        assertThrows(ResponseStatusException.class, () -> controller.add("Bearer secret-token", request));
        request.value = 5.0;
        when(categories.findAll()).thenReturn(List.of());
        assertThrows(ResponseStatusException.class, () -> controller.add("Bearer secret-token", request));
        verifyNoInteractions(costs);
    }
}

@WebMvcTest(value = McpApiController.class, properties = "bill.mcp.token=secret-token")
@Import(SecurityConfig.class)
class McpApiSecurityTest {
    @Autowired MockMvc mvc;
    @MockBean CategoryService categories;
    @MockBean CostService costs;

    @Test
    void mcpRouteUsesBearerAuthenticationInsteadOfFormLogin() throws Exception {
        mvc.perform(get("/api/mcp/categories"))
                .andExpect(status().isUnauthorized());
        when(categories.findAll()).thenReturn(List.of());
        mvc.perform(get("/api/mcp/categories").header("Authorization", "Bearer secret-token"))
                .andExpect(status().isOk());
    }
}
