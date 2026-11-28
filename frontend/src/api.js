import {api} from './services/api.js';
export const accesoDisponible=import.meta.env.DEV || Boolean(import.meta.env.VITE_API_URL);
export async function peticion(ruta,opciones) { const resultado=await api(ruta,opciones); return ruta==='/auth/login'?{perfil:resultado}:resultado; }
