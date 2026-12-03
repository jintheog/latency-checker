package com.example.latencychecker.domain.region.repository;

import com.example.latencychecker.domain.region.entity.Provider;
import com.example.latencychecker.domain.region.entity.Region;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Spring Data JPA 가 메서드 이름을 보고 SQL 을 자동으로 만들어 준다.
 */
public interface RegionRepository extends JpaRepository<Region, Long> {

    /** SELECT * FROM regions WHERE enabled = true ORDER BY provider, code */
    List<Region> findByEnabledTrueOrderByProviderAscCodeAsc();

    /** SELECT * FROM regions WHERE provider = ? AND enabled = true ORDER BY code */
    List<Region> findByProviderAndEnabledTrueOrderByCodeAsc(Provider provider);
}
