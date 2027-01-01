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
    @org.springframework.beans.factory.annotation.Value("${smartshop.fail-release:false}")
    private boolean failRelease;
    public InventoryService(ProductRepository products,ReservationRepository reservations) {
        this.products=products; this.reservations=reservations;
    }
    public record ProductView(String sku,String name,BigDecimal price,int stock){}
    public record ReserveRequest(@NotBlank @Size(max=36) String orderId,
        @NotBlank @Pattern(regexp="[A-Z0-9_-]{1,32}") String sku,
        @NotNull @Min(1) @Max(100) Integer quantity){}
    public record ReservationView(String orderId,String sku,int quantity,BigDecimal unitPrice,
                                  boolean released,java.time.Instant releasedAt){}
    public record ReleaseRequest(@NotBlank @Pattern(regexp="[A-Z0-9_-]{1,32}") String sku,
                                 @NotNull @Min(1) @Max(100) Integer quantity){}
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
        var existing=reservations.findForUpdate(request.orderId());
        if(existing.isPresent()){
            var r=existing.get();
            if(!r.getSku().equals(request.sku())||r.getQuantity()!=request.quantity())
                throw new ShopException(HttpStatus.CONFLICT,"RESERVATION_CONFLICT","Order ID already reserved with different details");
            if(r.isReleased())
                throw new ShopException(HttpStatus.CONFLICT,"RESERVATION_RELEASED","This reservation was already released; use a new order ID");
            return view(r);
        }
        p.reserve(request.quantity());
        return view(reservations.saveAndFlush(new Reservation(request.orderId(),p.getSku(),request.quantity(),p.getPrice())));
    }
    // Product and reservation changes commit atomically in Inventory DB only.
    // Lock in same order as reserve(): product first, reservation second.
    @Transactional
    public ReservationView release(String orderId,ReleaseRequest request){
        if(failRelease) throw new ShopException(HttpStatus.SERVICE_UNAVAILABLE,"SIMULATED_RELEASE_FAILURE","Lab fault: inventory release unavailable");
        Product product=products.findForUpdate(request.sku()).orElseThrow(()->new ShopException(
            HttpStatus.NOT_FOUND,"PRODUCT_NOT_FOUND","Unknown product"));
        Reservation r=reservations.findForUpdate(orderId).orElseThrow(()->new ShopException(
            HttpStatus.NOT_FOUND,"RESERVATION_NOT_FOUND","Cannot release a missing reservation"));
        if(!r.getSku().equals(request.sku())||r.getQuantity()!=request.quantity())
            throw new ShopException(HttpStatus.CONFLICT,"RESERVATION_CONFLICT","Reservation details do not match");
        if(!r.isReleased()){
            product.release(r.getQuantity());
            r.markReleased();
        }
        // Retain marker forever in this lab so retries cannot add stock twice.
        return view(r);
    }
    @Transactional(readOnly=true)
    public ReservationView get(String orderId){
        return reservations.findByOrderId(orderId).map(InventoryService::view).orElseThrow(
            ()->new ShopException(HttpStatus.NOT_FOUND,"RESERVATION_NOT_FOUND","No reservation for order"));
    }
    private static ReservationView view(Reservation r){
        return new ReservationView(r.getOrderId(),r.getSku(),r.getQuantity(),r.getUnitPrice(),r.isReleased(),r.getReleasedAt());
    }
}
