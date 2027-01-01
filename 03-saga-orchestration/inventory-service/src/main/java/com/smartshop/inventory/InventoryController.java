package com.smartshop.inventory;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController
@RequestMapping("/api")
public class InventoryController {
    private final InventoryService inventory;
    public InventoryController(InventoryService inventory){this.inventory=inventory;}
    @GetMapping("/products") public List<InventoryService.ProductView> products(){return inventory.list();}
    @PostMapping("/reservations") public InventoryService.ReservationView reserve(@Valid @RequestBody InventoryService.ReserveRequest request){return inventory.reserve(request);}
    // Internal lab API: callers must be trusted saga orchestrators.
    @PostMapping("/reservations/{orderId}/release")
    public InventoryService.ReservationView release(@PathVariable String orderId,@Valid @RequestBody InventoryService.ReleaseRequest request){
        return inventory.release(orderId,request);
    }
    @GetMapping("/reservations/{orderId}") public InventoryService.ReservationView reservation(@PathVariable String orderId){return inventory.get(orderId);}
}
