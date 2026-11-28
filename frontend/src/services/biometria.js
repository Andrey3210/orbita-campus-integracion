import {api} from './api.js';
export function disponible() { return window.isSecureContext && Boolean(window.PublicKeyCredential?.parseCreationOptionsFromJSON); }
export async function registrar(correo,clave) {
  if(!disponible()) throw new Error('Este navegador necesita HTTPS o localhost y compatibilidad con Windows Hello / passkeys.');
  const opciones=await api('/biometria/registro/opciones',{metodo:'POST',cuerpo:{correo,clave}});
  const credencial=(await navigator.credentials.create({publicKey:PublicKeyCredential.parseCreationOptionsFromJSON(opciones.publicKey)})).toJSON();
  return api('/biometria/registro/verificar',{metodo:'POST',cuerpo:credencial});
}
export async function entrar(correo) {
  if(!disponible()) throw new Error('Tu navegador no admite WebAuthn. Usa tu contraseña.');
  const opciones=await api('/biometria/login/opciones',{metodo:'POST',cuerpo:{correo}});
  const credencial=(await navigator.credentials.get({publicKey:PublicKeyCredential.parseRequestOptionsFromJSON(opciones.publicKey)})).toJSON();
  return {perfil:await api('/biometria/login/verificar',{metodo:'POST',cuerpo:credencial})};
}
export function mensajeBiometrico(error) { return error.name==='NotAllowedError'?'La verificación fue cancelada o venció. Puedes intentarlo de nuevo.':error.message; }
