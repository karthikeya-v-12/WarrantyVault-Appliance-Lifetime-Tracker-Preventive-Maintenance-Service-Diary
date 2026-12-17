package com.warrantyvault.repository;

import com.warrantyvault.entity.Appliance;
import com.warrantyvault.entity.WarrantyStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApplianceRepository extends JpaRepository<Appliance, Long> {

    List<Appliance> findByUserIdOrderByWarrantyExpiryDateAscIdDesc(Long userId);

    Optional<Appliance> findByIdAndUserId(Long id, Long userId);

    @Query("""
            SELECT a FROM Appliance a
            WHERE a.user.id = :userId
              AND (:status IS NULL OR a.status = :status)
              AND (
                    LOWER(a.itemName) LIKE :pattern
                 OR LOWER(a.brand) LIKE :pattern
                 OR LOWER(a.category) LIKE :pattern
              )
            ORDER BY a.warrantyExpiryDate ASC, a.id DESC
            """)
    List<Appliance> searchByUserIdAndFilters(
            @Param("userId") Long userId,
            @Param("status") WarrantyStatus status,
            @Param("pattern") String pattern
    );
}
