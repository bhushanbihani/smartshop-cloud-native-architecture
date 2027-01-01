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
            reservation.unitPrice()==null||reservation.unitPrice().signum()<=0||!Boolean.FALSE.equals(reservation.released()))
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
        if("DECLINED".equals(charge.status())){
            // Persist known decline before contacting Inventory so a crash is recoverable.
            finish(order,Status.PAYMENT_DECLINED_STOCK_RESERVED,"Payment declined; compensation required",HttpStatus.ACCEPTED);
            try{
                var recovered=recover(order.getId());
                return new Result(recovered.order().status()==Status.CANCELLED?HttpStatus.UNPROCESSABLE_ENTITY:HttpStatus.ACCEPTED,recovered.order());
            }catch(ShopException e){
                // Keep the new order ID visible even when the follow-up payment check is inconsistent.
                return verificationFailed(order.getId(),"Stored decline could not be verified; stock not released");
            }
        }
        return finish(order,Status.PAYMENT_UNKNOWN,"Unknown payment status; stock still reserved",HttpStatus.ACCEPTED);
    }
    private static final java.util.Set<Status> RECOVERABLE=java.util.EnumSet.of(
        Status.PAYMENT_DECLINED_STOCK_RESERVED,Status.PAYMENT_UNKNOWN,
        Status.COMPENSATION_PENDING,Status.COMPENSATION_FAILED);
    private static final java.util.Set<Status> IN_PROGRESS=java.util.EnumSet.of(Status.COMPENSATION_PENDING,Status.COMPENSATION_FAILED);
    // No transaction spans remote calls. Stored final payment result is rechecked on every attempt.
    public Result recover(String id){
        ShopOrder order=load(id);
        if(order.getStatus()==Status.CANCELLED) return new Result(HttpStatus.OK,view(order));
        if(!RECOVERABLE.contains(order.getStatus()))
            throw new ShopException(HttpStatus.CONFLICT,"ORDER_NOT_RECOVERABLE","Only declined, uncertain payment or compensation states can be recovered");
        RemoteClients.ChargeResponse paid;
        try{
            paid=remote.storedPayment(id);
        }catch(RestClientException e){
            // A missing, unreachable or malformed payment result is not proof of decline.
            return verificationFailed(id,"Payment verification unavailable; no release attempted by this recovery");
        }
        if(paid==null||!id.equals(paid.orderId())||paid.amount()==null||order.getTotal()==null||
            order.getTotal().compareTo(paid.amount())!=0||!"DECLINED".equals(paid.status())){
            throw new ShopException(HttpStatus.CONFLICT,"PAYMENT_NOT_CONFIRMED_DECLINED","Stock not released: stored payment is not a matching final decline");
        }
        // Conditional update prevents any stale recovery from overwriting terminal CANCELLED.
        int claimed=orders.transition(id,RECOVERABLE,Status.COMPENSATION_PENDING,"Stored payment declined; inventory release in progress");
        if(claimed==0){
            var current=load(id);
            return new Result(current.getStatus()==Status.CANCELLED?HttpStatus.OK:HttpStatus.ACCEPTED,view(current));
        }
        try{
            var released=remote.release(id,new RemoteClients.ReleaseRequest(order.getSku(),order.getQuantity()));
            if(released==null||!id.equals(released.orderId())||!order.getSku().equals(released.sku())||
               order.getQuantity()!=released.quantity()||!Boolean.TRUE.equals(released.released())){
                return compensationFailed(id,"Inventory release reply invalid; retry recovery");
            }
        }catch(RestClientException e){
            return compensationFailed(id,"Inventory release not confirmed; retry recovery safely");
        }
        // A valid release reply proves stock was restored, including a replay of a prior successful release.
        orders.transition(id,IN_PROGRESS,Status.CANCELLED,"Payment declined; inventory reservation released");
        var current=load(id);
        return new Result(current.getStatus()==Status.CANCELLED?HttpStatus.OK:HttpStatus.ACCEPTED,view(current));
    }
    private Result verificationFailed(String id,String detail){
        // Do not change PAYMENT_UNKNOWN into a known decline and never downgrade CANCELLED.
        orders.transition(id,java.util.Set.of(Status.PAYMENT_DECLINED_STOCK_RESERVED,Status.COMPENSATION_FAILED),
            Status.COMPENSATION_FAILED,detail);
        var current=load(id);
        return new Result(current.getStatus()==Status.CANCELLED?HttpStatus.OK:HttpStatus.ACCEPTED,view(current));
    }
    private Result compensationFailed(String id,String detail){
        orders.transition(id,java.util.Set.of(Status.COMPENSATION_PENDING),Status.COMPENSATION_FAILED,detail);
        var current=load(id);
        return new Result(current.getStatus()==Status.CANCELLED?HttpStatus.OK:HttpStatus.ACCEPTED,view(current));
    }
    private ShopOrder load(String id){
        return orders.findById(id).orElseThrow(()->new ShopException(HttpStatus.NOT_FOUND,"ORDER_NOT_FOUND","No order "+id));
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
