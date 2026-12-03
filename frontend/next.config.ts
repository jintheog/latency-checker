import type { NextConfig } from "next";
import { PHASE_DEVELOPMENT_SERVER } from "next/constants";

/**
 * Next.js 설정. 실행 방식(phase)에 따라 두 가지로 나뉜다.
 *
 * 1) 개발 (npm run dev)
 *    브라우저가 /api/... 로 요청하면 Next 개발 서버가 Spring Boot(기본 localhost:8080)로 대신 전달한다.
 *    → 운영에서 Nginx 가 하는 일을 개발 중에는 Next 가 흉내 낸다. 그래서 프론트 코드는 항상 "/api" 만 쓰면 된다.
 *
 * 2) 빌드 (npm run build)
 *    output: "export" → 서버 없이 동작하는 정적 파일(HTML/JS/CSS)을 out/ 폴더에 만든다.
 *    운영에서는 이 out/ 을 Nginx 가 그대로 서빙하고, /api 요청만 Internal LB(WAS)로 프록시한다.
 */
export default function nextConfig(phase: string): NextConfig {
  if (phase === PHASE_DEVELOPMENT_SERVER) {
    // 백엔드 주소를 바꾸고 싶으면 환경변수로: $env:API_PROXY_TARGET = "http://localhost:8081"
    const apiTarget = process.env.API_PROXY_TARGET ?? "http://localhost:8080";
    return {
      async rewrites() {
        return [{ source: "/api/:path*", destination: `${apiTarget}/api/:path*` }];
      },
    };
  }

  return { output: "export" };
}
