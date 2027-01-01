package com.smartshop.inventory;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "products")
public class Product {
    @Id @Column(length=32) private String sku;
    @Column(nullable=false, length=100) private String name;
    @Column(nullable=false, precision=12, scale=2) private BigDecimal price;
    @Column(nullable=false) private int stock;
    protected Product() {}
    public Product(String sku, String name, BigDecimal price, int stock) {
        this.sku=sku; this.name=name; this.price=price; this.stock=stock;
    }
    public String getSku() { return sku; }
    public String getName() { return name; }
    public BigDecimal getPrice() { return price; }
    public int getStock() { return stock; }
    void release(int quantity) {
        if(quantity<=0) throw new IllegalArgumentException("Quantity must be positive");
        stock=Math.addExact(stock,quantity);
    }
    void reserve(int quantity) {
        if (quantity <= 0) throw new IllegalArgumentException("Quantity must be positive");
        if (stock < quantity) throw new com.smartshop.inventory.ShopException(
            org.springframework.http.HttpStatus.CONFLICT, "INSUFFICIENT_STOCK", "Not enough stock for " + sku);
        stock -= quantity;
    }
}
