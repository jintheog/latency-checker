package com.example.latencychecker.domain.region.entity;

/**
 * 클라우드 제공자. DB 에는 이름 그대로(문자열) 저장된다.
 */
public enum Provider {
    AWS,
    GCP,
    AZURE,
    ZADARA
}
