FROM node:20-alpine
WORKDIR /app
COPY package*.json .
RUN npm ci
COPY src ./src
ENV PORT=3200
EXPOSE 3200
CMD ["node_modules/.bin/tsx", "src/index.ts"]
