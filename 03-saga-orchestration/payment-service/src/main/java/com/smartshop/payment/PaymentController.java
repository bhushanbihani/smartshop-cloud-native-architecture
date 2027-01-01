package com.smartshop.payment;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/payments")
public class PaymentController {
    private final PaymentService payments;
    public PaymentController(PaymentService payments){this.payments=payments;}
    @PostMapping public PaymentService.PaymentView charge(@Valid @RequestBody PaymentService.ChargeRequest request){return payments.charge(request);}
    @GetMapping("/order/{orderId}") public PaymentService.PaymentView find(@PathVariable String orderId){return payments.find(orderId);}
}
