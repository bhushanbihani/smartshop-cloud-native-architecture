package com.smartshop.inventory;
import jakarta.persistence.*;
import java.math.BigDecimal;
@Entity
@Table(name="reservations")
public class Reservation {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false,unique=true,length=36) private String orderId;
    @Column(nullable=false,length=32) private String sku;
    @Column(nullable=false) private int quantity;
    @Column(nullable=false,precision=12,scale=2) private BigDecimal unitPrice;
    @Column(nullable=false,columnDefinition="boolean default false") private boolean released;
    @Column(name="released_at") private java.time.Instant releasedAt;
    protected Reservation() {}
    Reservation(String orderId,String sku,int quantity,BigDecimal unitPrice) {
        this.orderId=orderId; this.sku=sku; this.quantity=quantity; this.unitPrice=unitPrice;
    }
    public String getOrderId(){return orderId;}
    public String getSku(){return sku;}
    public int getQuantity(){return quantity;}
    public BigDecimal getUnitPrice(){return unitPrice;}
    public boolean isReleased(){return released;}
    public java.time.Instant getReleasedAt(){return releasedAt;}
    void markReleased(){released=true;releasedAt=java.time.Instant.now();}
}
