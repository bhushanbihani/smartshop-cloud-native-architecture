package com.smartshop.payment;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
@Entity
@Table(name="payments")
public class Payment {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false,unique=true) private Long orderId;
    @Column(nullable=false,precision=14,scale=2) private BigDecimal amount;
    @Column(nullable=false,length=20) private String status;
    @Column(nullable=false) private Instant createdAt;
    protected Payment() {}
    Payment(Long orderId,BigDecimal amount,boolean approved) {
        this.orderId=orderId; this.amount=amount;
        status=approved?"APPROVED":"DECLINED"; createdAt=Instant.now();
    }
    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public BigDecimal getAmount() { return amount; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
