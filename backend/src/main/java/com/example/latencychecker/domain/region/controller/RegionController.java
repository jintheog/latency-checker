package com.example.latencychecker.domain.region.controller;

import com.example.latencychecker.domain.region.dto.RegionResponse;
import com.example.latencychecker.domain.region.entity.Provider;
import com.example.latencychecker.domain.region.service.RegionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/regions")
@RequiredArgsConstructor
public class RegionController {

    private final RegionService regionService;

    /**
     * GET /api/regions            → 전체 리전
     * GET /api/regions?provider=AWS → AWS 리전만
     * 잘못된 provider 값이면 GlobalExceptionHandler 가 400 으로 응답한다.
     */
    @GetMapping
    public List<RegionResponse> getRegions(@RequestParam(required = false) Provider provider) {
        return regionService.getRegions(provider);
    }
}
