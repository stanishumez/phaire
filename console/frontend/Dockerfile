FROM node:22-alpine AS build
WORKDIR /app
COPY package*.json .
RUN npm ci
COPY . .
ARG VITE_LANGFUSE_URL
ARG VITE_DEPLOYMENT_LABEL
ENV VITE_LANGFUSE_URL=$VITE_LANGFUSE_URL VITE_DEPLOYMENT_LABEL=$VITE_DEPLOYMENT_LABEL
RUN npm run build

FROM nginx:alpine
COPY --from=build /app/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
