package com.smartshop.payment;
import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.http.HttpStatus;
import com.smartshop.common.ShopException;
@Service
public class PaymentService {
    public enum Outcome { SUCCESS, FAIL }
    public record PaymentView(Long id,Long orderId,BigDecimal amount,String status,Instant createdAt) {}
    private final PaymentRepository payments;
    public PaymentService(PaymentRepository payments) { this.payments=payments; }
    @Transactional(propagation=Propagation.MANDATORY)
    public void charge(Long orderId,BigDecimal amount,Outcome outcome) {
        boolean approved=outcome==Outcome.SUCCESS;
        payments.saveAndFlush(new Payment(orderId,amount,approved));
        if (!approved) throw new ShopException(HttpStatus.UNPROCESSABLE_ENTITY,
            "PAYMENT_DECLINED","Simulated payment declined; order, stock and payment changes rolled back");
    }
    @Transactional(readOnly=true)
    public PaymentView find(Long orderId) {
        return payments.findByOrderId(orderId)
            .map(p -> new PaymentView(p.getId(),p.getOrderId(),p.getAmount(),p.getStatus(),p.getCreatedAt()))
            .orElseThrow(() -> new ShopException(HttpStatus.NOT_FOUND,"PAYMENT_NOT_FOUND","No payment for order "+orderId));
    }
}
