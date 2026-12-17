package com.warrantyvault.repository;

import com.warrantyvault.entity.MaintenanceRecord;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MaintenanceRecordRepository extends JpaRepository<MaintenanceRecord, Long> {

    List<MaintenanceRecord> findByApplianceIdAndUserIdOrderByServiceDateDescIdDesc(Long applianceId, Long userId);
}
