package com.gaonsehhar.repository;

import java.util.List;
import java.util.Optional;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.gaonsehhar.order.OrderItem;

import com.gaonsehhar.order.Order;

public interface OrderRepository extends JpaRepository<Order,Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.razorpayOrderId = :razorpayOrderId")
    Optional<Order> findByRazorpayOrderIdForUpdate(@Param("razorpayOrderId") String razorpayOrderId);

    @Query("select o.id from Order o where o.paymentMethod = com.gaonsehhar.order.PaymentMethod.RAZORPAY and o.paymentStatus = com.gaonsehhar.order.PaymentStatus.PENDING and o.status = com.gaonsehhar.order.OrderStatus.PLACED and o.createdAt < :before")
    List<Long> findUnpaidOnlineOrderIds(@Param("before") Instant before);

    
    List<Order> findByBuyerIdOrderByCreatedAtDesc(Long buyerId); 
    Optional<Order> findByIdempotencyKey(String idempotencyKey);
    Optional<Order> findByIdAndBuyerId(Long id, Long buyerId);

    /** Orders that count towards revenue (everything except cancelled) since the given instant. */
    @Query("select distinct o from Order o join fetch o.items i join fetch i.seller where o.createdAt >= :since and o.status <> com.gaonsehhar.order.OrderStatus.CANCELLED order by o.createdAt desc")
    List<Order> findRevenueOrdersSince(@Param("since") Instant since);

    /** One seller's sold lines (not cancelled) since the given instant, newest first. */
    @Query("select i from OrderItem i join fetch i.order o where i.seller.id = :sellerId and o.createdAt >= :since and o.status <> com.gaonsehhar.order.OrderStatus.CANCELLED order by o.createdAt desc")
    List<OrderItem> findSellerItemsSince(@Param("sellerId") Long sellerId, @Param("since") Instant since);

}
