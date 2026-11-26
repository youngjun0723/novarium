# 클라이언트 이미지 (docker-compose.yml, M8-4): Node에서 빌드 → nginx가 정적 파일을 주고 /api는 서버로 넘긴다
# pixelfx를 GitHub에서 받으므로 git이 있는 Debian 기반 node 이미지를 쓴다
FROM node:22 AS build
WORKDIR /src
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /src/dist /usr/share/nginx/html
