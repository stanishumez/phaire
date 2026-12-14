FROM node:20-alpine
WORKDIR /app
COPY package*.json .
RUN npm ci
COPY src ./src
ENV PORT=3100
ENV LOG_LEVEL=info
EXPOSE 3100
CMD ["node_modules/.bin/tsx", "src/index.ts"]
