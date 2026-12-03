import type { Metadata } from "next";
import "./globals.css";

/**
 * 모든 페이지를 감싸는 공통 틀 (HTML 의 <html>, <body>).
 * Next.js 는 src/app/layout.tsx 를 자동으로 찾아서 쓴다.
 */
export const metadata: Metadata = {
  title: "Cloud Region Latency Checker",
  description: "Zadara 한국 리전에서 각 클라우드 리전까지의 네트워크 지연 시간",
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="ko">
      <body>{children}</body>
    </html>
  );
}
