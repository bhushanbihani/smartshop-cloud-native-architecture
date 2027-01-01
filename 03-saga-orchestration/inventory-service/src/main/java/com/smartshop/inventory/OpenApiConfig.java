package com.smartshop.inventory;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.*;
@Configuration
public class OpenApiConfig {
    @Bean OpenAPI smartShopApi() {
        return new OpenAPI().info(new Info().title("SmartShop Saga Inventory API").version("3.0.0")
            .description("Local architecture lab. Simulated payments only."));
    }
}
