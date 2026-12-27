# syntax=docker/dockerfile:1

# ---------- Frontend build ----------
FROM node:24-slim AS build

WORKDIR /app

# Копируем файлы зависимостей
COPY tasktracker-frontend/package.json tasktracker-frontend/package-lock.json ./

# Устанавливаем зависимости
RUN --mount=type=cache,target=/root/.npm npm ci

# Копируем исходный код frontend
COPY tasktracker-frontend/ ./

# Собираем frontend
RUN npm run build

# ---------- Nginx ----------
FROM nginx:1.30.9-alpine

COPY docker/frontend/nginx.conf /etc/nginx/nginx.conf
COPY docker/frontend/default.conf /etc/nginx/conf.d/default.conf

# Копируем результат сборки
COPY --from=build /app/dist /usr/share/nginx/html

USER nginx
EXPOSE 8080
