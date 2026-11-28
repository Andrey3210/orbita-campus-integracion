const origen=(import.meta.env.VITE_API_URL || '').replace(/\/$/,'');
let csrf;
export async function token() {
  const res=await fetch(origen+'/api/auth/csrf',{credentials:'include',cache:'no-store'});
  if(!res.ok) { const error=new Error('No se pudo establecer una conexión segura con la API.');error.estado=res.status;if(res.status===401)window.dispatchEvent(new Event('sesion-vencida'));throw error; }
  csrf=await res.json(); return csrf;
}
export async function api(ruta,{metodo='GET',cuerpo,signal}={}) {
  const headers={};
  if(metodo!=='GET') { const t=await token(); headers[t.headerName]=t.token; }
  if(cuerpo!==undefined) headers['Content-Type']='application/json';
  let res;
  try { res=await fetch(origen+'/api'+ruta,{method:metodo,headers,credentials:'include',cache:'no-store',body:cuerpo===undefined?undefined:JSON.stringify(cuerpo),signal}); }
  catch(error) { if(error.name==='AbortError') throw error; throw new Error('No se pudo conectar con el servidor. Revisa tu conexión y vuelve a intentarlo.'); }
  const datos=res.status===204?null:await res.json().catch(()=>null);
  if(!res.ok) {
    const error=new Error(datos?.mensaje || 'No se pudo completar la solicitud.'); error.estado=res.status;
    if(res.status===401 && ruta!=='/auth/me' && !ruta.startsWith('/auth/login') && !ruta.startsWith('/biometria/login')) window.dispatchEvent(new Event('sesion-vencida'));
    throw error;
  }
  if(ruta==='/auth/login' || ruta==='/auth/salir' || ruta==='/biometria/login/verificar') csrf=undefined;
  return datos;
}
