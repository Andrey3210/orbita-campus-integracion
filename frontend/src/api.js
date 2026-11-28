import {api} from './services/api.js';
export const accesoDisponible=true;
export async function peticion(ruta,opciones) { const resultado=await api(ruta,opciones); return ruta==='/auth/login'?{perfil:resultado}:resultado; }
