package com.smartshop.order;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
@Component
public class RemoteClients {
    private final RestClient inventory;
    private final RestClient payment;
    public record ReservationRequest(String orderId,String sku,int quantity){}
    public record ReservationResponse(String orderId,String sku,int quantity,BigDecimal unitPrice,Boolean released){}
    public record ReleaseRequest(String sku,int quantity){}
    public record ChargeRequest(String orderId,BigDecimal amount,OrderRequest.Outcome paymentOutcome){}
    public record ChargeResponse(Long id,String orderId,BigDecimal amount,String status){}
    public RemoteClients(@Value("${smartshop.inventory-url}") String inventoryUrl,
                         @Value("${smartshop.payment-url}") String paymentUrl){
        var http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        var factory=new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(4));
        inventory=RestClient.builder().baseUrl(inventoryUrl).requestFactory(factory).build();
        payment=RestClient.builder().baseUrl(paymentUrl).requestFactory(factory).build();
    }
    public ReservationResponse reserve(ReservationRequest request){
        return inventory.post().uri("/api/reservations").body(request).retrieve().body(ReservationResponse.class);
    }
    public ReservationResponse release(String orderId,ReleaseRequest request){
        return inventory.post().uri("/api/reservations/{orderId}/release",orderId).body(request).retrieve().body(ReservationResponse.class);
    }
    public ChargeResponse storedPayment(String orderId){
        return payment.get().uri("/api/payments/order/{orderId}",orderId).retrieve().body(ChargeResponse.class);
    }
    public ChargeResponse charge(ChargeRequest request){
        return payment.post().uri("/api/payments").body(request).retrieve().body(ChargeResponse.class);
    }
}
