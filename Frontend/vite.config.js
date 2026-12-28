import {defineConfig} from 'vite';
export default defineConfig({build:{outDir:'../Backend/api-gateway/src/main/resources/static',emptyOutDir:true},server:{proxy:Object.fromEntries(['/api','/auth','/swagger-ui','/v3','/openapi'].map(path=>[path,'http://127.0.0.1:8180']))}});
