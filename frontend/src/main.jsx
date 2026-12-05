import {useEffect,useReducer,useRef,useState} from 'react';
import {createRoot} from 'react-dom/client';
import {Acceso,Marca,MiCuenta} from './cuenta.jsx';
import {api} from './services/api.js';
import {normalizar,operaciones,roles,correoValido} from './modelo.js';
import './estilos.css';
import './academico.css';

function useRuta() {
  const [ruta,setRuta]=useState(location.hash.slice(1)||'inicio');
  useEffect(()=>{ const cambiar=()=>setRuta(location.hash.slice(1)||'inicio'); window.addEventListener('hashchange',cambiar); return ()=>window.removeEventListener('hashchange',cambiar); },[]);
  return ruta;
}
function Cronometro({correo,onSalir}) {
  const clave='orbita-actividad:'+correo;
  const ultimo=useRef(Number(localStorage.getItem(clave))||Date.now());
  const ultimoPing=useRef(Date.now()); const saliendo=useRef(false);
  const [segundos,setSegundos]=useState(600);
  useEffect(()=>{
    const actividad=()=>{ if(Date.now()-ultimo.current>1000) { ultimo.current=Date.now(); localStorage.setItem(clave,String(ultimo.current)); } };
    const compartir=e=>{ if(e.key===clave) ultimo.current=Number(e.newValue)||ultimo.current; };
    const eventos=['pointerdown','click','keydown','scroll','touchstart']; eventos.forEach(e=>window.addEventListener(e,actividad,{passive:true})); window.addEventListener('storage',compartir);
    const reloj=setInterval(()=>{
      const resto=Math.max(0,Math.ceil((600000-(Date.now()-ultimo.current))/1000)); setSegundos(resto);
      if(resto===0 && !saliendo.current) { saliendo.current=true; onSalir('Sesión cerrada tras 10 minutos de inactividad.'); }
      // Una consulta de estado de sesión no es actividad del usuario.
      if(ultimo.current>ultimoPing.current && Date.now()-ultimoPing.current>15000) { ultimoPing.current=Date.now(); api('/auth/ping').catch(()=>{}); }
    },1000);
    return ()=>{ clearInterval(reloj); eventos.forEach(e=>window.removeEventListener(e,actividad)); window.removeEventListener('storage',compartir); };
  },[clave,onSalir]);
  return <span className={'cronometro '+(segundos<=60?'urgente':'')} role="timer" aria-label="Tiempo restante por inactividad">Inactividad <strong>{String(Math.floor(segundos/60)).padStart(2,'0')}:{String(segundos%60).padStart(2,'0')}</strong></span>;
}
function Aplicacion() {
  const ruta=useRuta(); const [sesion,setSesion]=useState(undefined); const [mensaje,setMensaje]=useState('');
  useEffect(()=>{ if(sesion)document.title=(ruta==='inicio'?'Inicio':ruta[0].toUpperCase()+ruta.slice(1))+' · Órbita Campus'; },[ruta,sesion]);
  useEffect(()=>{ api('/auth/me').then(perfil=>setSesion({perfil})).catch(()=>setSesion(null));
    const vencer=()=>{ setSesion(null); setMensaje('La sesión venció, fue cerrada o se inició otra sesión con tu cuenta.'); location.hash='acceso'; };
    window.addEventListener('sesion-vencida',vencer); return ()=>window.removeEventListener('sesion-vencida',vencer);
  },[]);
  function entrar(valor) { setSesion(valor); if(valor) localStorage.setItem('orbita-actividad:'+valor.perfil.correo,String(Date.now())); }
  async function salir(texto='Sesión cerrada.') {
    try { await api('/auth/salir',{metodo:'POST'}); setSesion(null); setMensaje(texto); location.hash='acceso'; }
    catch(error) { if(error.estado===401) { setSesion(null); setMensaje(texto); } else setMensaje('No se pudo confirmar el cierre en el servidor. '+error.message); }
  }
  if(sesion===undefined) return <main className="espera" role="status">Conectando con Órbita Campus…</main>;
  if(!sesion) return <Acceso ruta={ruta} onSesion={entrar} mensaje={mensaje} avisar={setMensaje} destino="inicio"/>;
  const admin=sesion.perfil.rol==='ADMINISTRADOR';
  const items=[['inicio','Inicio'],...(admin?[['estudiantes','Estudiantes'],['docentes','Docentes'],['cursos','Cursos']]:[]),['academico','Mis cursos'],['cuenta','Mi cuenta']];
  const restringido=['estudiantes','docentes','cursos'].includes(ruta)&&!admin;
  return <><a className="salto" href="#contenido">Ir al contenido</a><aside className="navegacion"><Marca/><nav aria-label="Navegación principal">{items.map(([id,texto])=><a key={id} href={'#'+id} aria-current={ruta===id?'page':undefined}>{texto}</a>)}</nav><small>Grupo 7 · UNMSM<br/>Gestión académica</small></aside>
    <div className="espacio"><header className="cabecera"><span className="modo">{roles[sesion.perfil.rol]}</span><button className="secundario" onClick={()=>salir()}>Cerrar sesión</button><Cronometro correo={sesion.perfil.correo} onSalir={salir}/></header><main id="contenido">
    {mensaje&&<p className="aviso" role="status">{mensaje}<button className="cerrar-aviso" aria-label="Cerrar aviso" onClick={()=>setMensaje('')}>×</button></p>}
    {restringido?<section className="panel"><h1>Acceso no autorizado</h1><p>Solo administración puede gestionar estos registros.</p><a href="#inicio">Volver al inicio</a></section>
      :ruta==='estudiantes'?<Gestor key="estudiantes" tipo="estudiantes"/>
      :ruta==='docentes'?<Gestor key="docentes" tipo="docentes"/>
      :ruta==='cursos'?<Gestor key="cursos" tipo="cursos"/>
      :ruta==='academico'?<Academico sesion={sesion}/>
      :ruta==='cuenta'?<MiCuenta sesion={sesion} onSesion={entrar} avisar={setMensaje}/>
      :<Inicio sesion={sesion} admin={admin}/>}
    </main><footer className="pie-academico">Órbita Campus · React + Spring Boot + PostgreSQL</footer></div></>;
}
function Inicio({sesion,admin}) {
  return <><div className="titular"><div><p className="sobretitulo">CAMPUS / GESTIÓN ACADÉMICA</p><h1>Tu campus, conectado.</h1><p>Bienvenido, {sesion.perfil.nombre}.</p></div></div><section className="resumen-principal bienvenida"><img src="./campus-tablero.jpg" alt="Vista referencial de un campus universitario"/><div><strong>ÓRBITA CAMPUS</strong><h2>Un espacio para avanzar.</h2><p>Organiza la vida académica con información actualizada y acceso institucional.</p><a className="primario" href={admin?'#estudiantes':'#academico'}>{admin?'Gestionar estudiantes':'Ver mis cursos'}</a></div></section><div className="accesos">{(admin?[['estudiantes','01','Estudiantes','Registra, busca y actualiza la información estudiantil.'],['docentes','02','Docentes','Administra el equipo docente y sus cuentas institucionales.'],['cursos','03','Cursos','Organiza cursos y matrículas.']]:[['academico','01','Mis cursos','Consulta tus cursos y calificaciones según tu rol.'],['cuenta','02','Tu cuenta','Activa Windows Hello y administra tu contraseña.']]).map(([id,n,t,p])=><a className="panel acceso" key={id} href={'#'+id}><span>{n}</span><h2>{t}</h2><p>{p}</p><b>Abrir sección →</b></a>)}</div><section className="panel nota-seguridad"><h2>Tu cuenta está protegida</h2><p>Una sesión activa por cuenta, 6 intentos incorrectos como máximo y cierre automático tras 10 minutos sin actividad. Activa el acceso biométrico desde Mi cuenta.</p></section></>;
}
const vacios={estudiantes:{codigo:'',nombre:'',correo:'',carrera:''},docentes:{nombre:'',correo:'',clave:''},cursos:{codigo:'',nombre:'',docenteId:''}};
function Gestor({tipo}) {
  const [registros,setRegistros]=useState([]); const [docentes,setDocentes]=useState([]); const [cargando,setCargando]=useState(true); const [error,setError]=useState(''); const [exito,setExito]=useState('');
  const [busqueda,setBusqueda]=useState(''); const [form,setForm]=useState(vacios[tipo]); const [editando,setEditando]=useState(null); const [borrar,setBorrar]=useState(null); const [ocupado,setOcupado]=useState(false);
  const [operacion,dispatch]=useReducer(operaciones,{revision:0,ultimo:''});
  const titulo=tipo[0].toUpperCase()+tipo.slice(1);
  useEffect(()=>{ const controller=new AbortController(); setCargando(true); setError('');
    Promise.all([api('/'+tipo,{signal:controller.signal}),tipo==='cursos'?api('/docentes',{signal:controller.signal}):Promise.resolve([])])
      .then(([datos,profesores])=>{ setRegistros(datos); setDocentes(profesores); }).catch(e=>{ if(e.name!=='AbortError') setError(e.message); }).finally(()=>{ if(!controller.signal.aborted) setCargando(false); });
    return ()=>controller.abort();
  },[tipo,operacion.revision]);
  const lista=registros.filter(r=>normalizar(r.nombre).includes(normalizar(busqueda)));
  function campo(e) { setForm({...form,[e.target.name]:e.target.value}); }
  function cancelar() { setEditando(null); setForm(vacios[tipo]); }
  async function guardar(e) {
    e.preventDefault(); setError(''); setExito('');
    if(form.correo&&!correoValido(form.correo)) { setError('Usa un correo institucional válido de la UNMSM.'); return; }
    if(tipo==='docentes' && (!editando||form.clave) && (form.clave.length<12||!/[\p{L}]/u.test(form.clave)||!/[\p{Nd}]/u.test(form.clave)||new TextEncoder().encode(form.clave).length>72)) { setError('La contraseña debe tener al menos 12 caracteres, una letra y un número, y máximo 72 bytes.'); return; }
    setOcupado(true);
    try { await api('/'+tipo+(editando?'/'+editando:''),{metodo:editando?'PUT':'POST',cuerpo:{...form,...(tipo==='cursos'?{docenteId:Number(form.docenteId)}:{})}}); dispatch({tipo:editando?'editar':'agregar'}); cancelar(); setExito('Registro guardado correctamente.'); }
    catch(e) { setError(e.message); } finally { setOcupado(false); }
  }
  async function eliminar() { setOcupado(true); setError(''); setExito(''); try { await api('/'+tipo+'/'+borrar.id,{metodo:'DELETE'}); if(editando===borrar.id) cancelar(); setBorrar(null); dispatch({tipo:'eliminar'}); setExito('Registro eliminado correctamente.'); } catch(e) { setError(e.message); } finally { setOcupado(false); } }
  return <><div className="titular"><div><p className="sobretitulo">ADMINISTRACIÓN ACADÉMICA</p><h1>{titulo}</h1><p>{registros.length} {tipo} registrados · {lista.length} en esta búsqueda</p></div><button className="secundario" disabled={ocupado||cargando} onClick={()=>dispatch({tipo:'recargar'})}>Actualizar lista</button></div>
    {error&&<p className="aviso error" role="alert">{error}</p>}{exito&&<p className="aviso" role="status">{exito}</p>}
    <div className="gestion-grid"><section className="panel"><h2>{editando?'Editar registro':'Nuevo registro'}</h2><form className="formulario" onSubmit={guardar} aria-busy={ocupado}>
      {'codigo' in form&&<label>Código<input name="codigo" value={form.codigo} onChange={campo} required pattern="[A-Za-z0-9-]{4,12}" maxLength={12}/></label>}
      <label>Nombre completo<input name="nombre" value={form.nombre} onChange={campo} required maxLength={100}/></label>
      {'correo' in form&&<label>Correo institucional<input name="correo" value={form.correo} onChange={campo} type="email" required maxLength={150} placeholder="ejemplo@unmsm.edu.pe"/></label>}
      {'carrera' in form&&<label>Carrera<input name="carrera" value={form.carrera} onChange={campo} required maxLength={100}/></label>}
      {tipo==='docentes'&&<label>{editando?'Nueva contraseña (opcional)':'Contraseña inicial'}<input name="clave" value={form.clave} onChange={campo} type="password" required={!editando} minLength={12} maxLength={72} autoComplete="new-password"/><small>12 caracteres como mínimo, una letra y un número.</small></label>}
      {tipo==='cursos'&&<label>Docente<select name="docenteId" value={form.docenteId} onChange={campo} required><option value="">Selecciona un docente</option>{docentes.map(d=><option key={d.id} value={d.id}>{d.nombre}</option>)}</select></label>}
      <div className="acciones"><button className="primario" disabled={ocupado}>{ocupado?'Guardando…':editando?'Guardar cambios':'Registrar'}</button>{editando&&<button className="secundario" type="button" disabled={ocupado} onClick={cancelar}>Cancelar</button>}</div>
    </form></section><section className="panel lista-registros"><label className="buscador">Buscar por nombre<input value={busqueda} onChange={e=>setBusqueda(e.target.value)} placeholder="Escribe un nombre…" type="search"/></label>
    {cargando?<p role="status" className="vacio">Cargando registros…</p>:lista.length===0?<p className="vacio">No hay resultados para mostrar.</p>:<div className="tabla-scroll"><table><thead><tr><th>Registro</th><th>{tipo==='cursos'?'Docente':'Información'}</th><th>Acciones</th></tr></thead><tbody>{lista.map(r=><tr key={r.id}><td><strong>{r.nombre}</strong><small>{r.codigo||'#'+r.id}</small></td><td>{tipo==='cursos'?r.docente:r.correo}{r.carrera&&<small>{r.carrera}</small>}</td><td><div className="acciones"><button className="secundario" disabled={ocupado} onClick={()=>{setEditando(r.id);setForm({...vacios[tipo],...r,clave:''});}}>Editar</button><button className="peligro" disabled={ocupado} onClick={()=>setBorrar(r)}>Eliminar</button></div></td></tr>)}</tbody></table></div>}
    </section></div>{tipo==='cursos'&&<Matriculas cursos={registros}/>}
    {borrar&&<div className="velo"><section className="panel confirmacion" role="alertdialog" aria-modal="true" aria-labelledby="eliminar-titulo"><h2 id="eliminar-titulo">Eliminar a {borrar.nombre}</h2><p>Se retirará el registro y sus matrículas relacionadas. Esta acción no puede deshacerse.</p><div className="acciones"><button autoFocus className="secundario" disabled={ocupado} onClick={()=>setBorrar(null)}>Cancelar</button><button className="peligro" disabled={ocupado} onClick={eliminar}>Confirmar eliminación</button></div></section></div>}
  </>;
}
function Matriculas({cursos}) {
  const [estudiantes,setEstudiantes]=useState([]); const [curso,setCurso]=useState(''); const [estudiante,setEstudiante]=useState(''); const [mensaje,setMensaje]=useState(''); const [error,setError]=useState(''); const [ocupado,setOcupado]=useState(false);
  useEffect(()=>{ api('/estudiantes').then(setEstudiantes).catch(e=>setError(e.message)); },[]);
  async function enviar(e) { e.preventDefault(); setOcupado(true); setError(''); setMensaje(''); try { await api('/cursos/'+curso+'/matriculas',{metodo:'POST',cuerpo:{estudianteId:Number(estudiante)}}); setMensaje('Estudiante matriculado correctamente.'); } catch(e) { setError(e.message); } finally { setOcupado(false); } }
  return <section className="panel matriculas"><h2>Matricular estudiante</h2>{error&&<p className="aviso error" role="alert">{error}</p>}{mensaje&&<p className="aviso" role="status">{mensaje}</p>}<form className="formulario horizontal" onSubmit={enviar}><label>Curso<select required value={curso} onChange={e=>setCurso(e.target.value)}><option value="">Selecciona un curso</option>{cursos.map(c=><option key={c.id} value={c.id}>{c.nombre}</option>)}</select></label><label>Estudiante<select required value={estudiante} onChange={e=>setEstudiante(e.target.value)}><option value="">Selecciona un estudiante</option>{estudiantes.map(s=><option key={s.id} value={s.id}>{s.nombre}</option>)}</select></label><button className="primario" disabled={ocupado}>Matricular</button></form></section>;
}
function Academico({sesion}) {
  const [cursos,setCursos]=useState([]); const [seleccion,setSeleccion]=useState(''); const [notas,setNotas]=useState([]); const [error,setError]=useState(''); const [mensaje,setMensaje]=useState(''); const [cargando,setCargando]=useState(true);
  const docente=sesion.perfil.rol==='DOCENTE';
  useEffect(()=>{ api('/academico/cursos').then(setCursos).catch(e=>setError(e.message)).finally(()=>setCargando(false)); },[]);
  useEffect(()=>{ setNotas([]); if(!seleccion) return; const abort=new AbortController(); setCargando(true); setError(''); api('/academico/cursos/'+seleccion+'/notas',{signal:abort.signal}).then(setNotas).catch(e=>{if(e.name!=='AbortError')setError(e.message);}).finally(()=>{if(!abort.signal.aborted)setCargando(false);}); return ()=>abort.abort(); },[seleccion]);
  async function guardar(id,nota) { setError(''); setMensaje(''); await api('/academico/cursos/'+seleccion+'/notas/'+id,{metodo:'PUT',cuerpo:{nota:Number(nota)}}).then(()=>setMensaje('Calificación guardada correctamente.')).catch(e=>{setError(e.message);throw e;}); }
  return <><div className="titular"><div><p className="sobretitulo">ESPACIO ACADÉMICO</p><h1>Mis cursos</h1><p>{docente?'Consulta tus cursos y registra las calificaciones.':'Consulta los cursos y las calificaciones disponibles para tu cuenta.'}</p></div></div>{error&&<p className="aviso error" role="alert">{error}</p>}{mensaje&&<p className="aviso" role="status">{mensaje}</p>}<section className="panel"><label className="buscador">Selecciona un curso<select value={seleccion} onChange={e=>setSeleccion(e.target.value)}><option value="">Selecciona un curso</option>{cursos.map(c=><option value={c.id} key={c.id}>{c.codigo} · {c.nombre}</option>)}</select></label>{cargando?<p role="status">Cargando…</p>:!seleccion?<p className="vacio">{cursos.length?'Elige un curso para consultar el detalle.':'No tienes cursos asignados.'}</p>:notas.length===0?<p className="vacio">El curso todavía no tiene matrículas.</p>:<div className="tabla-scroll"><table><thead><tr><th>Código</th><th>Estudiante</th><th>Calificación</th></tr></thead><tbody>{notas.map(n=><tr key={n.id}><td>{n.codigo}</td><td>{n.nombre}</td><td>{docente?<Nota key={seleccion+':'+n.id} registro={n} guardar={guardar}/>:n.nota??'Pendiente'}</td></tr>)}</tbody></table></div>}</section></>;
}
function Nota({registro,guardar}) { const [valor,setValor]=useState(registro.nota??''); const [ocupado,setOcupado]=useState(false); return <form className="acciones nota-form" onSubmit={async e=>{e.preventDefault();setOcupado(true);try{await guardar(registro.id,valor);}catch{}finally{setOcupado(false);}}}><input aria-label={'Nota de '+registro.nombre} type="number" min="0" max="20" step="0.01" required value={valor} onChange={e=>setValor(e.target.value)}/><button className="primario" disabled={ocupado}>Guardar</button></form>; }
createRoot(document.getElementById('root')).render(<Aplicacion/>);
