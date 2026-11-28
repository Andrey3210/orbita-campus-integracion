import test from 'node:test'; import assert from 'node:assert/strict';
import {correoValido,normalizar,operaciones} from './modelo.js';
test('conserva validación institucional y rechaza dominios suplantados',()=>{assert.ok(correoValido(' andrey.zafra@unmsm.edu.pe '));for(const correo of ['x@gmail.com','x@sub.unmsm.edu.pe','x@unmsm.edu.pe.evil.com','a..b@unmsm.edu.pe','a'.repeat(65)+'@unmsm.edu.pe'])assert.equal(correoValido(correo),false);});
test('búsqueda por nombre ignora tildes y mayúsculas',()=>assert.equal(normalizar('  Ándrés  '),'andres'));
test('reducer coordina recarga después de agregar y eliminar',()=>{let s={revision:0,ultimo:''};s=operaciones(s,{tipo:'agregar'});s=operaciones(s,{tipo:'eliminar'});assert.equal(s.revision,2);assert.equal(s.ultimo,'eliminar');});
