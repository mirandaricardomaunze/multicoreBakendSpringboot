# Aplicação web (React) — só ficheiros estáticos. O Caddy do deploy encaminha para aqui tudo o que não é
# /api, /portal, /loja nem /downloads (docs/DEPLOY_VPS_SPEC.md § Aplicação web). Sem portas publicadas.
FROM node:22-alpine AS build
# O build corre no VPS ao lado do sistema em produção: memória do Node limitada.
ENV NODE_OPTIONS="--max-old-space-size=768"
# Não usar /app: a aplicação é servida em /app/ e o Vite confundia o endereço /app/index.html (página da
# aplicação) com o ficheiro /app/index.html (página pública), e a página pública saía do build sem index.html.
WORKDIR /build
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
# tsc + harness da web + vite build: uma regra partida impede a imagem de ser criada.
RUN npm run build

FROM nginx:1.27-alpine
COPY deploy/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /build/dist /usr/share/nginx/html
EXPOSE 80
