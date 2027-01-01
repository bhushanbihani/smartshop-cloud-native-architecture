package com.smartshop.order;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
@Entity
@Table(name="orders")
public class ShopOrder {
    public enum Status { PENDING, CONFIRMED }
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false,length=32) private String sku;
    @Column(nullable=false) private int quantity;
    @Column(nullable=false,precision=14,scale=2) private BigDecimal total;
    @Column(nullable=false,length=100) private String customer;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private Status status;
    @Column(nullable=false) private Instant createdAt;
    protected ShopOrder() {}
    ShopOrder(String sku,int quantity,BigDecimal total,String customer) {
        this.sku=sku; this.quantity=quantity; this.total=total; this.customer=customer;
        status=Status.PENDING; createdAt=Instant.now();
    }
    void confirm() { status=Status.CONFIRMED; }
    public Long getId() { return id; }
    public String getSku() { return sku; }
    public int getQuantity() { return quantity; }
    public BigDecimal getTotal() { return total; }
    public String getCustomer() { return customer; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
