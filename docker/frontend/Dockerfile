# syntax=docker/dockerfile:1

FROM node:24-slim AS build

WORKDIR /app

COPY tasktracker-frontend/package.json tasktracker-frontend/package-lock.json ./

RUN --mount=type=cache,target=/root/.npm npm ci

COPY tasktracker-frontend/ ./

RUN npm run build

FROM nginx:1.30.9-alpine

COPY docker/frontend/nginx.conf /etc/nginx/nginx.conf
COPY docker/frontend/default.conf /etc/nginx/conf.d/default.conf

COPY --from=build /app/dist /usr/share/nginx/html

USER nginx
EXPOSE 8080