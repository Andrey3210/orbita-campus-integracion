import {defineConfig} from 'vite';
export default defineConfig({base:'./',esbuild:{jsx:'automatic'},server:{proxy:{'/api':process.env.API_PROXY || 'http://127.0.0.1:8080'}}});
