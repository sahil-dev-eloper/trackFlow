package com.trackflow.repository;

import com.trackflow.model.OrderEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<OrderEntity, UUID> {

    List<OrderEntity> findTop50ByOrderByCreatedAtDesc();
}
