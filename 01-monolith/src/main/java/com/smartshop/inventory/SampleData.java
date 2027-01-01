package com.smartshop.inventory;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
@Component
@ConditionalOnProperty(name="smartshop.seed-data",havingValue="true",matchIfMissing=true)
public class SampleData implements CommandLineRunner {
    private final ProductRepository products;
    public SampleData(ProductRepository products) { this.products=products; }
    @Override public void run(String... args) {
        List<Product> samples=List.of(
            new Product("MOBILE01","Smartphone",new BigDecimal("15000.00"),12),
            new Product("LAPTOP01","Laptop",new BigDecimal("50000.00"),5),
            new Product("HEADSET01","Wireless Headset",new BigDecimal("1500.00"),20));
        for (Product p:samples) {
            if (!products.existsById(p.getSku())) products.save(p);
        }
    }
}
