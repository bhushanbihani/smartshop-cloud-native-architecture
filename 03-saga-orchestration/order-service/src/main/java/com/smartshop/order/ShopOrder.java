package com.smartshop.order;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
@Entity
@Table(name="orders")
public class ShopOrder {
    public enum Status {PENDING, STOCK_RESERVED, CONFIRMED, INVENTORY_REJECTED,
        INVENTORY_UNKNOWN, PAYMENT_DECLINED_STOCK_RESERVED, PAYMENT_UNKNOWN, COMPENSATION_PENDING, COMPENSATION_FAILED, CANCELLED}
    @Id @Column(length=36) private String id;
    @Column(nullable=false,length=100) private String customer;
    @Column(nullable=false,length=32) private String sku;
    @Column(nullable=false) private int quantity;
    @Column(precision=14,scale=2) private BigDecimal total;
    @Enumerated(EnumType.STRING) @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR) @Column(nullable=false,length=40) private Status status;
    @Column(nullable=false) private Instant createdAt;
    @Column(length=200) private String detail;
    protected ShopOrder(){}
    ShopOrder(String id,String customer,String sku,int quantity){
        this.id=id;this.customer=customer;this.sku=sku;this.quantity=quantity;createdAt=Instant.now();
        status=Status.PENDING;detail="Order created; inventory not yet confirmed";
    }
    void update(Status status,String detail){this.status=status;this.detail=detail;}
    void reserve(BigDecimal total){this.total=total;update(Status.STOCK_RESERVED,"Inventory committed in its own database");}
    public String getId(){return id;}
    public String getCustomer(){return customer;}
    public String getSku(){return sku;}
    public int getQuantity(){return quantity;}
    public BigDecimal getTotal(){return total;}
    public Status getStatus(){return status;}
    public Instant getCreatedAt(){return createdAt;}
    public String getDetail(){return detail;}
}
