package com.smartshop.order;
import jakarta.validation.constraints.*;
import com.smartshop.payment.PaymentService.Outcome;
public record OrderRequest(
    @NotBlank @Size(max=100) String customer,
    @NotBlank @Pattern(regexp="[A-Z0-9_-]{1,32}") String sku,
    @NotNull @Min(1) @Max(100) Integer quantity,
    @NotNull Outcome paymentOutcome
) {}
