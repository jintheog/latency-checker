package com.example.latencychecker.domain.region.service;

import com.example.latencychecker.domain.region.dto.RegionResponse;
import com.example.latencychecker.domain.region.entity.Provider;
import com.example.latencychecker.domain.region.entity.Region;
import com.example.latencychecker.domain.region.repository.RegionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor // final 필드를 받는 생성자를 만들어 준다 → 생성자 주입
@Transactional(readOnly = true)
public class RegionService {

    private final RegionRepository regionRepository;

    /**
     * 사용 중(enabled)인 리전 목록을 돌려준다.
     *
     * @param provider null 이면 전체, 값이 있으면 해당 클라우드만
     */
    public List<RegionResponse> getRegions(Provider provider) {
        List<Region> regions = (provider == null)
                ? regionRepository.findByEnabledTrueOrderByProviderAscCodeAsc()
                : regionRepository.findByProviderAndEnabledTrueOrderByCodeAsc(provider);

        return regions.stream()
                .map(RegionResponse::from)
                .toList();
    }
}
