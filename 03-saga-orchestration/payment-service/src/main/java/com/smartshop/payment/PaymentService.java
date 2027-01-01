package com.smartshop.payment;
import java.math.BigDecimal;
import java.time.Instant;
import jakarta.validation.constraints.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
@Service
public class PaymentService {
    public enum Outcome{SUCCESS,FAIL}
    public record ChargeRequest(@NotBlank @Size(max=36) String orderId,
        @NotNull @DecimalMin("0.01") @Digits(integer=12,fraction=2) BigDecimal amount,
        @NotNull Outcome paymentOutcome){}
    public record PaymentView(Long id,String orderId,BigDecimal amount,String status,Instant createdAt){}
    private final PaymentRepository payments;
    public PaymentService(PaymentRepository payments){this.payments=payments;}
    @Transactional
    public PaymentView charge(ChargeRequest request){
        String status=request.paymentOutcome()==Outcome.SUCCESS?"APPROVED":"DECLINED";
        var prior=payments.findByOrderId(request.orderId());
        if(prior.isPresent()){
            var p=prior.get();
            if(p.getAmount().compareTo(request.amount())!=0||!p.getStatus().equals(status))
                throw new ShopException(HttpStatus.CONFLICT,"PAYMENT_CONFLICT","Order already has a different payment result");
            return view(p);
        }
        // Declines are durable business outcomes, not transaction exceptions.
        return view(payments.saveAndFlush(new Payment(request.orderId(),request.amount(),status)));
    }
    @Transactional(readOnly=true)
    public PaymentView find(String orderId){
        return payments.findByOrderId(orderId).map(PaymentService::view).orElseThrow(
          ()->new ShopException(HttpStatus.NOT_FOUND,"PAYMENT_NOT_FOUND","No payment for order"));
    }
    private static PaymentView view(Payment p){return new PaymentView(p.getId(),p.getOrderId(),p.getAmount(),p.getStatus(),p.getCreatedAt());}
}
