package com.smartshop.order;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import com.smartshop.inventory.InventoryService;
import com.smartshop.payment.PaymentService;
import com.smartshop.common.ShopException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Sort;
@Service
public class OrderService {
    private final OrderRepository orders;
    private final InventoryService inventory;
    private final PaymentService payments;
    public OrderService(OrderRepository orders,InventoryService inventory,PaymentService payments) {
        this.orders=orders; this.inventory=inventory; this.payments=payments;
    }
    public record OrderView(Long id,String customer,String sku,int quantity,BigDecimal total,
                            ShopOrder.Status status,Instant createdAt) {}
    // Single local transaction. All three modules join this transaction.
    @Transactional
    public OrderView place(OrderRequest request) {
        var reserved=inventory.reserve(request.sku(),request.quantity());
        var total=reserved.unitPrice().multiply(BigDecimal.valueOf(request.quantity()));
        var order=orders.saveAndFlush(new ShopOrder(reserved.sku(),request.quantity(),total,request.customer().trim()));
        payments.charge(order.getId(),total,request.paymentOutcome());
        order.confirm();
        return view(order);
    }
    @Transactional(readOnly=true)
    public List<OrderView> list() {
        return orders.findAll(Sort.by(Sort.Direction.DESC,"id")).stream().map(OrderService::view).toList();
    }
    @Transactional(readOnly=true)
    public OrderView find(Long id) {
        return orders.findById(id).map(OrderService::view).orElseThrow(() ->
          new ShopException(HttpStatus.NOT_FOUND,"ORDER_NOT_FOUND","No order "+id));
    }
    private static OrderView view(ShopOrder o) {
        return new OrderView(o.getId(),o.getCustomer(),o.getSku(),o.getQuantity(),o.getTotal(),o.getStatus(),o.getCreatedAt());
    }
}
