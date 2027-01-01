package com.smartshop.order;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import java.util.Collection;
import com.smartshop.order.ShopOrder.Status;
public interface OrderRepository extends JpaRepository<ShopOrder,String>{
    @Modifying(clearAutomatically=true,flushAutomatically=true)
    @Transactional
    @Query("update ShopOrder o set o.status = :target, o.detail = :detail where o.id = :id and o.status in :allowed")
    int transition(@Param("id") String id,@Param("allowed") Collection<Status> allowed,
                   @Param("target") Status target,@Param("detail") String detail);
}
