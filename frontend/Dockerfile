# WEB(Nginx + Next.js 정적 빌드) 이미지
#
# 멀티 스테이지 빌드
#   - 빌드 단계: Node 로 `npm run build` → out/ 폴더에 정적 파일(HTML/JS/CSS) 생성
#   - 실행 단계: Nginx 에 out/ 만 복사. Node 는 서버에 필요 없다.
#
# 빌드:  docker build -t latency-checker-web ./frontend

# ---------- 1) 빌드 단계 ----------
FROM node:22-alpine AS build
WORKDIR /app

# package*.json 을 먼저 복사해서 설치 → 소스만 바뀌면 npm ci 단계는 캐시를 쓴다
COPY package.json package-lock.json ./
RUN npm ci

COPY . .
RUN npm run build

# ---------- 2) 실행 단계 ----------
FROM nginx:1.28-alpine

# Nginx 공식 이미지는 시작할 때 /etc/nginx/templates/*.template 안의 ${환경변수} 를
# 실제 값으로 바꿔서 /etc/nginx/conf.d/ 에 설정 파일을 만든다.
# → 같은 이미지로 로컬/서버 어디서든 API_UPSTREAM 만 바꿔서 쓸 수 있다.
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/out /usr/share/nginx/html

EXPOSE 80
