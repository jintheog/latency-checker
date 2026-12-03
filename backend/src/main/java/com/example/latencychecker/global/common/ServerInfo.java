package com.example.latencychecker.global.common;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * 이 서버(WAS)에 대한 정보.
 * hostname 은 측정 기록(measured_by)과 Redis 락의 주인 표시에 함께 쓴다.
 */
public final class ServerInfo {

    /** 앱이 켜질 때 한 번만 구한다. 배포하면 was-1 / was-2 처럼 서버마다 다르게 나온다. */
    private static final String HOSTNAME = resolveHostname();

    private ServerInfo() {
    }

    public static String hostname() {
        return HOSTNAME;
    }

    private static String resolveHostname() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            return "unknown";
        }
    }
}
