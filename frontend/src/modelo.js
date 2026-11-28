export const roles={ADMINISTRADOR:'Administrador',DOCENTE:'Docente',ESTUDIANTE:'Estudiante'};
// Conservada del proyecto original.
export const correoInstitucional=/^[a-z0-9_+%-]+(?:\.[a-z0-9_+%-]+)*@unmsm\.edu\.pe$/i;
export function correoValido(valor) { const c=valor.trim(); return correoInstitucional.test(c) && c.indexOf('@')<=64; }
export const normalizar=valor=>valor.normalize('NFD').replace(/\p{Diacritic}/gu,'').trim().toLowerCase();
export function operaciones(state,accion) {
  switch(accion.tipo) {
    case 'agregar': return {revision:state.revision+1,ultimo:'agregar'};
    case 'eliminar': return {revision:state.revision+1,ultimo:'eliminar'};
    case 'editar': case 'recargar': return {revision:state.revision+1,ultimo:accion.tipo};
    default: return state;
  }
}
