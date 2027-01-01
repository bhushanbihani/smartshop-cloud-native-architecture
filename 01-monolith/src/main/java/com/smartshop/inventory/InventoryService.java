package com.smartshop.inventory;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.http.HttpStatus;
import com.smartshop.common.ShopException;
@Service
public class InventoryService {
    private final ProductRepository products;
    public InventoryService(ProductRepository products) { this.products=products; }
    public record ProductView(String sku, String name, BigDecimal price, int stock) {}
    public record Reservation(String sku, BigDecimal unitPrice) {}
    @Transactional(readOnly=true)
    public List<ProductView> list() {
        return products.findAll(org.springframework.data.domain.Sort.by("sku")).stream()
            .map(p -> new ProductView(p.getSku(),p.getName(),p.getPrice(),p.getStock())).toList();
    }
    @Transactional(propagation=Propagation.MANDATORY)
    public Reservation reserve(String sku, int quantity) {
        Product p=products.findForUpdate(sku).orElseThrow(() ->
            new ShopException(HttpStatus.NOT_FOUND,"PRODUCT_NOT_FOUND","Unknown product: "+sku));
        p.reserve(quantity);
        return new Reservation(p.getSku(),p.getPrice());
    }
}
