# Chỉ dùng khi chạy cả bộ bằng docker compose ở máy mình; khi deploy thì frontend lên Vercel/Cloudflare Pages.
FROM node:22-alpine AS build
WORKDIR /app
COPY package*.json ./
RUN npm install
COPY . .
RUN npm run build

FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
