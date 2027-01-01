package com.smartshop.payment;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/payments")
public class PaymentController {
    private final PaymentService payments;
    public PaymentController(PaymentService payments) { this.payments=payments; }
    @GetMapping("/order/{orderId}")
    public PaymentService.PaymentView byOrder(@PathVariable Long orderId) { return payments.find(orderId); }
}
