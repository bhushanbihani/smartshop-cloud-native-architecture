package com.smartshop.inventory;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
@Service
public class InventoryService {
    private final ProductRepository products;
    private final ReservationRepository reservations;
    public InventoryService(ProductRepository products,ReservationRepository reservations) {
        this.products=products; this.reservations=reservations;
    }
    public record ProductView(String sku,String name,BigDecimal price,int stock){}
    public record ReserveRequest(@NotBlank @Size(max=36) String orderId,
        @NotBlank @Pattern(regexp="[A-Z0-9_-]{1,32}") String sku,
        @NotNull @Min(1) @Max(100) Integer quantity){}
    public record ReservationView(String orderId,String sku,int quantity,BigDecimal unitPrice){}
    @Transactional(readOnly=true)
    public List<ProductView> list(){
        return products.findAll(org.springframework.data.domain.Sort.by("sku")).stream()
            .map(p->new ProductView(p.getSku(),p.getName(),p.getPrice(),p.getStock())).toList();
    }
    // This local transaction belongs only to Inventory's database.
    @Transactional
    public ReservationView reserve(ReserveRequest request){
        Product p=products.findForUpdate(request.sku()).orElseThrow(()->new ShopException(
            HttpStatus.NOT_FOUND,"PRODUCT_NOT_FOUND","Unknown product: "+request.sku()));
        var existing=reservations.findByOrderId(request.orderId());
        if(existing.isPresent()){
            var r=existing.get();
            if(!r.getSku().equals(request.sku())||r.getQuantity()!=request.quantity())
                throw new ShopException(HttpStatus.CONFLICT,"RESERVATION_CONFLICT","Order ID already reserved with different details");
            return view(r);
        }
        p.reserve(request.quantity());
        return view(reservations.saveAndFlush(new Reservation(request.orderId(),p.getSku(),request.quantity(),p.getPrice())));
    }
    @Transactional(readOnly=true)
    public ReservationView get(String orderId){
        return reservations.findByOrderId(orderId).map(InventoryService::view).orElseThrow(
            ()->new ShopException(HttpStatus.NOT_FOUND,"RESERVATION_NOT_FOUND","No reservation for order"));
    }
    private static ReservationView view(Reservation r){
        return new ReservationView(r.getOrderId(),r.getSku(),r.getQuantity(),r.getUnitPrice());
    }
}
