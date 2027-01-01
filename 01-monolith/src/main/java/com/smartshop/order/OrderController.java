package com.smartshop.order;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orders;
    public OrderController(OrderService orders) { this.orders=orders; }
    @PostMapping
    public ResponseEntity<OrderService.OrderView> place(@Valid @RequestBody OrderRequest request) {
        var order=orders.place(request);
        return ResponseEntity.created(URI.create("/api/orders/"+order.id())).body(order);
    }
    @GetMapping public List<OrderService.OrderView> list() { return orders.list(); }
    @GetMapping("/{id}") public OrderService.OrderView find(@PathVariable Long id) { return orders.find(id); }
}
