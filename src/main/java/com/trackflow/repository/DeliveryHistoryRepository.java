package com.trackflow.repository;

import com.trackflow.model.DeliveryHistoryEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryHistoryRepository extends JpaRepository<DeliveryHistoryEntity, UUID> {

    boolean existsByEventId(UUID eventId);

    List<DeliveryHistoryEntity> findByOrderIdOrderByChangedAtAsc(UUID orderId);
}
