package dev.akashmg.dealpilot.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface DealRepository extends JpaRepository<Deal, Long> {
    List<Deal> findAllByOrderByLastActivityAtDesc();
    List<Deal> findByCompanyContainingIgnoreCase(String company);
}
