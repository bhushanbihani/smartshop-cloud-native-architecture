package com.smartshop.order;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.List;
import java.time.Instant;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import com.smartshop.order.ShopOrder.Status;
@Service
public class OrderService {
    private final OrderRepository orders;
    private final RemoteClients remote;
    public OrderService(OrderRepository orders,RemoteClients remote){this.orders=orders;this.remote=remote;}
    public record OrderView(String id,String customer,String sku,int quantity,BigDecimal total,Status status,Instant createdAt,String detail){}
    public record Result(HttpStatus httpStatus,OrderView order){}
    // Intentionally NOT @Transactional: remote service commits cannot join an Order DB transaction.
    public Result place(OrderRequest request){
        var order=orders.saveAndFlush(new ShopOrder(UUID.randomUUID().toString(),request.customer().trim(),request.sku(),request.quantity()));
        RemoteClients.ReservationResponse reservation;
        try{
            reservation=remote.reserve(new RemoteClients.ReservationRequest(order.getId(),order.getSku(),order.getQuantity()));
        }catch(RestClientResponseException e){
            // Only explicit business rejection codes mean inventory made no new reservation.
            // Any other response is treated conservatively as an unknown outcome.
            String code="";
            try{
                var error=e.getResponseBodyAs(java.util.Map.class);
                if(error!=null) code=String.valueOf(error.get("code"));
            }catch(RuntimeException ignored){}
            if((e.getStatusCode().value()==404&&"PRODUCT_NOT_FOUND".equals(code))||
               (e.getStatusCode().value()==409&&"INSUFFICIENT_STOCK".equals(code)))
                return finish(order,Status.INVENTORY_REJECTED,"Inventory rejected request; payment not attempted",HttpStatus.CONFLICT);
            return finish(order,Status.INVENTORY_UNKNOWN,"Inventory outcome uncertain; payment not attempted",HttpStatus.ACCEPTED);
        }catch(RestClientException e){
            return finish(order,Status.INVENTORY_UNKNOWN,"Inventory unreachable or response invalid; payment not attempted",HttpStatus.ACCEPTED);
        }
        if(reservation==null||!order.getId().equals(reservation.orderId())||
            !order.getSku().equals(reservation.sku())||order.getQuantity()!=reservation.quantity()||
            reservation.unitPrice()==null||reservation.unitPrice().signum()<=0)
            return finish(order,Status.INVENTORY_UNKNOWN,"Inventory returned an unexpected response",HttpStatus.ACCEPTED);
        order.reserve(reservation.unitPrice().multiply(BigDecimal.valueOf(order.getQuantity())));
        order=orders.saveAndFlush(order);
        RemoteClients.ChargeResponse charge;
        try{
            charge=remote.charge(new RemoteClients.ChargeRequest(order.getId(),order.getTotal(),request.paymentOutcome()));
        }catch(RestClientException e){
            return finish(order,Status.PAYMENT_UNKNOWN,"Stock remains reserved; payment outcome uncertain. Reconcile before retrying.",HttpStatus.ACCEPTED);
        }
        if(charge==null||!order.getId().equals(charge.orderId())||charge.amount()==null||order.getTotal().compareTo(charge.amount())!=0)
            return finish(order,Status.PAYMENT_UNKNOWN,"Unexpected payment response; reconcile before retrying.",HttpStatus.ACCEPTED);
        if("APPROVED".equals(charge.status()))
            return finish(order,Status.CONFIRMED,"Inventory and payment confirmed",HttpStatus.CREATED);
        if("DECLINED".equals(charge.status()))
            return finish(order,Status.PAYMENT_DECLINED_STOCK_RESERVED,"Payment declined; stock still reserved. Compensation is a later lab.",HttpStatus.UNPROCESSABLE_ENTITY);
        return finish(order,Status.PAYMENT_UNKNOWN,"Unknown payment status; stock still reserved",HttpStatus.ACCEPTED);
    }
    private Result finish(ShopOrder order,Status status,String detail,HttpStatus http){
        order.update(status,detail);
        return new Result(http,view(orders.saveAndFlush(order)));
    }
    public List<OrderView> list(){return orders.findAll(Sort.by(Sort.Direction.DESC,"createdAt")).stream().map(OrderService::view).toList();}
    public OrderView find(String id){return orders.findById(id).map(OrderService::view).orElseThrow(
        ()->new ShopException(HttpStatus.NOT_FOUND,"ORDER_NOT_FOUND","No order "+id));}
    private static OrderView view(ShopOrder o){return new OrderView(o.getId(),o.getCustomer(),o.getSku(),o.getQuantity(),o.getTotal(),o.getStatus(),o.getCreatedAt(),o.getDetail());}
}
