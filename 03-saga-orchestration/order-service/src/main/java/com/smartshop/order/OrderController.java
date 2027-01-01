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
    public OrderController(OrderService orders){this.orders=orders;}
    @PostMapping public ResponseEntity<OrderService.OrderView> place(@Valid @RequestBody OrderRequest request){
        var result=orders.place(request);
        return ResponseEntity.status(result.httpStatus()).location(URI.create("/api/orders/"+result.order().id())).body(result.order());
    }
    @PostMapping("/{id}/recover")
    public ResponseEntity<OrderService.OrderView> recover(@PathVariable String id){
        var result=orders.recover(id);
        return ResponseEntity.status(result.httpStatus()).body(result.order());
    }
    @GetMapping public List<OrderService.OrderView> list(){return orders.list();}
    @GetMapping("/{id}") public OrderService.OrderView find(@PathVariable String id){return orders.find(id);}
}
