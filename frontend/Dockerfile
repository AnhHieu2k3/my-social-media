# syntax=docker/dockerfile:1
# docker build -t frontend:0.0.1-SNAPSHOT frontend
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npm run build

FROM nginx:1.27-alpine
# The nginx image fills ${GATEWAY_URL} into templates at container start.
COPY nginx.conf /etc/nginx/templates/default.conf.template
ENV GATEWAY_URL=http://gateway:8080
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
