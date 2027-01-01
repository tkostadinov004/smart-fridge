package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.config.OpenApiConfig;
import bg.sofia.uni.fmi.smartfridge.service.contract.AccountService;
import bg.sofia.uni.fmi.smartfridge.service.contract.FridgeService;
import bg.sofia.uni.fmi.smartfridge.service.contract.FridgeViewService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderExecutionService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderFlowService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderService;
import bg.sofia.uni.fmi.smartfridge.service.contract.PaymentService;
import bg.sofia.uni.fmi.smartfridge.service.contract.PolicyService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ProductService;
import bg.sofia.uni.fmi.smartfridge.service.contract.RecipeService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReplenishmentService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReportService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ShoppingService;
import bg.sofia.uni.fmi.smartfridge.utils.JwtUtils;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.core.properties.SwaggerUiOAuthProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springdoc.webmvc.ui.SwaggerConfig;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@Import(OpenApiConfig.class)
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class,
        SpringDocWebMvcConfiguration.class, SwaggerConfig.class, SwaggerUiConfigProperties.class,
        SwaggerUiOAuthProperties.class})
@MockitoBean(types = {AccountService.class, FridgeService.class, FridgeViewService.class, JwtUtils.class,
        OrderExecutionService.class, OrderFlowService.class, OrderService.class, PaymentService.class,
        PolicyService.class, ProductService.class, RecipeService.class, ReplenishmentService.class,
        ReportService.class, ShoppingService.class})
public class OpenApiTests extends BaseControllerTests {

    @Test
    public void testSwaggerUi_OpensWithoutToken() throws Exception {
        mockMvc.perform(get("/swagger-ui")).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    public void testApiDocs_DescribeEveryEndpointAndField() throws Exception {
        JsonNode docs = docs();
        List<String> undocumented = new ArrayList<>();
        docs.path("paths").properties().forEach(path -> path.getValue().properties().forEach(method -> {
            JsonNode operation = method.getValue();
            String name = method.getKey() + " " + path.getKey();
            if (!operation.hasNonNull("summary") || !operation.path("responses").has("500")) {
                undocumented.add(name);
            }
            operation.path("parameters").forEach(parameter -> {
                if (!parameter.hasNonNull("description")) {
                    undocumented.add(name + " " + parameter.path("name").asText());
                }
            });
        }));
        docs.path("components").path("schemas").properties().forEach(schema ->
                schema.getValue().path("properties").properties().forEach(field -> {
                    if (!field.getValue().hasNonNull("description")) {
                        undocumented.add(schema.getKey() + "." + field.getKey());
                    }
                }));

        assertThat(docs.path("paths").size()).isPositive();
        assertThat(undocumented).isEmpty();
    }

    @Test
    public void testApiDocs_RequireTokenExceptForAuth() throws Exception {
        JsonNode docs = docs();

        assertThat(docs.path("security").path(0).has("bearerAuth")).isTrue();
        assertThat(docs.path("paths").path("/api/auth/login").path("post").path("security")).isEmpty();
        assertThat(docs.path("paths").path("/api/fridge").path("get").has("security")).isFalse();
    }

    private JsonNode docs() throws Exception {
        return OBJECT_MAPPER.readTree(mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
    }
}
