package com.smartshop.inventory;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController
@RequestMapping("/api/products")
public class InventoryController {
    private final InventoryService inventory;
    public InventoryController(InventoryService inventory) { this.inventory=inventory; }
    @GetMapping
    public List<InventoryService.ProductView> products() { return inventory.list(); }
}
