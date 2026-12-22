// Pruebas de la lógica del programa de la hoja: node --test sheets_backend/codigo.test.js
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const Module = require('node:module');

// Codigo.gs es JavaScript de Apps Script; se carga como módulo de node.
const archivo = path.join(__dirname, 'Codigo.gs');
const m = new Module(archivo, module);
m.filename = archivo;
m._compile(require('node:fs').readFileSync(archivo, 'utf8'), archivo);
const g = m.exports;

let siguienteFila = 2;
function contacto(extra) {
  return {
    fila: siguienteFila++, prioridad: 10, calificacion: 'A', segmento: 'Referido',
    nombre: 'Lid Ana María', telefono: '+57 320 111 2233', ciudad: 'Cartago',
    sno: String(siguienteFila), accion: '', fechaAccion: '', estado: 'Pendiente',
    ultimoContacto: '', proximoSeguimiento: '', notas: '', bloque: '',
    ultimoCanal: '', llamadas: 0, whatsapps: 0, noContesto: 0,
    fechasSinRespuesta: '', fechaContesto: '', numeroEquivocado: false,
    proximoPaso: '', ...extra,
  };
}

const HOY = '2026-12-22';

test('el bloque se llena por Acción marcada y luego por prioridad', () => {
  const lista = [
    contacto({ prioridad: 5 }),
    contacto({ prioridad: 1 }),
    contacto({ prioridad: 50, accion: 'Llamada' }),
    contacto({ prioridad: 2, estado: 'Interesado' }), // ya avanzó: no entra
    contacto({ prioridad: 3, telefono: '' }), // sin teléfono: no entra
    contacto({ prioridad: 4, numeroEquivocado: true }),
  ];
  const cambios = g.asignarBloques(lista, HOY, 2);
  assert.deepEqual(cambios.map((c) => c.fila), [lista[2].fila, lista[1].fila]);
  assert.ok(cambios.every((c) => c.bloque === HOY));
});

test('los no contactados de ayer pasan a hoy y no se exceden por eso', () => {
  const ayer = '2026-12-21';
  const pendiente = contacto({ bloque: ayer });
  const llamado = contacto({ bloque: ayer, ultimoContacto: ayer, estado: 'No contesta' });
  const nuevos = [contacto({ prioridad: 1 }), contacto({ prioridad: 2 })];
  const cambios = g.asignarBloques([pendiente, llamado, ...nuevos], HOY, 2);
  // El pendiente pasa a hoy; el llamado ayer no; se completa con 1 nuevo.
  assert.deepEqual(cambios.map((c) => c.fila), [pendiente.fila, nuevos[0].fila]);
});

test('si hay más pendientes que el tamaño, todos pasan igual', () => {
  const ayer = '2026-12-21';
  const pendientes = [1, 2, 3].map(() => contacto({ bloque: ayer }));
  const cambios = g.asignarBloques([...pendientes, contacto()], HOY, 2);
  assert.equal(cambios.length, 3);
});

test('no contestó: suma intento, guarda la fecha y queda para mañana', () => {
  const c = contacto({ noContesto: 1, fechasSinRespuesta: '20/12' });
  const r = g.aplicarAccion(c, { canal: 'llamada', resultado: 'no_contesto' }, HOY, '10:15');
  assert.equal(r.cambios.estado, 'No contesta');
  assert.equal(r.cambios.noContesto, 2);
  assert.equal(r.cambios.fechasSinRespuesta, '20/12, 22/12');
  assert.equal(r.cambios.proximoSeguimiento, '2026-12-23');
  assert.match(r.cambios.proximoPaso, /Volver a llamar/);
  assert.equal(r.cambios.llamadas, 1);
  assert.equal(r.cambios.accion, 'Llamada');
  assert.equal(r.cambios.fechaAccion, HOY); // Q vacía: se llena
  assert.equal(r.cambios.ultimoContacto, HOY);
  assert.equal(r.registro.resultado, 'No contestó');
});

test('Fecha calificación (Q) no se sobrescribe si ya tenía fecha', () => {
  const c = contacto({ accion: 'WhatsApp', fechaAccion: '2026-12-03' });
  const r = g.aplicarAccion(c, { canal: 'llamada', resultado: 'no_contesto' }, HOY);
  assert.equal('fechaAccion' in r.cambios, false);
  assert.equal(r.cambios.accion, 'Llamada');
});

test('WhatsApp enviado: mañana confirmar si respondió y si no llamar', () => {
  const r = g.aplicarAccion(contacto(), { canal: 'whatsapp', resultado: 'enviado' }, HOY);
  assert.equal(r.cambios.estado, 'Contactado');
  assert.equal(r.cambios.whatsapps, 1);
  assert.equal(r.cambios.proximoSeguimiento, '2026-12-23');
  assert.equal(r.cambios.proximoPaso, 'Confirmar si respondió; si no, llamar');
});

test('contestó e interesado: fecha en que contestó y seguimiento', () => {
  const r = g.aplicarAccion(contacto(),
    { canal: 'llamada', resultado: 'contesto', estado: 'Interesado', nota: 'Quiere info' }, HOY);
  assert.equal(r.cambios.estado, 'Interesado');
  assert.equal(r.cambios.fechaContesto, HOY);
  assert.equal(r.cambios.proximoSeguimiento, '2026-12-24');
  assert.match(r.cambios.notas, /22\/12 Llamada: Contestó – Quiere info/);
});

test('agendado con fecha elegida y paso propio', () => {
  const r = g.aplicarAccion(contacto(), {
    canal: 'llamada', resultado: 'contesto', estado: 'Agendado',
    proximaFecha: '2026-12-28', proximoPaso: 'Café en Cartago 4 p. m.',
  }, HOY);
  assert.equal(r.cambios.proximoSeguimiento, '2026-12-28');
  assert.equal(r.cambios.proximoPaso, 'Café en Cartago 4 p. m.');
});

test('número equivocado: sale de bloques y seguimientos', () => {
  const r = g.aplicarAccion(contacto(), { canal: 'llamada', resultado: 'numero_equivocado' }, HOY);
  assert.equal(r.cambios.estado, 'Número equivocado');
  assert.equal(r.cambios.numeroEquivocado, 'Sí');
  assert.equal(r.cambios.proximoSeguimiento, '');
  const actualizado = g.conCambios(contacto(), r.cambios);
  assert.equal(actualizado.numeroEquivocado, true);
  assert.equal(g.esCandidato({ ...actualizado, bloque: '' }, '2026-12-30'), false);
});

test('no contestó no degrada a alguien que ya estaba interesado', () => {
  const r = g.aplicarAccion(contacto({ estado: 'Interesado' }),
    { canal: 'llamada', resultado: 'no_contesto' }, HOY);
  assert.equal(r.cambios.estado, 'Interesado');
});

test('estadísticas del día y resumen sin IA', () => {
  const lista = [
    contacto({ bloque: HOY, ultimoContacto: HOY }),
    contacto({ bloque: HOY }),
  ];
  const registros = [
    { fecha: HOY, canal: 'Llamada', resultado: 'No contestó', estado: 'No contesta' },
    { fecha: HOY, canal: 'Llamada', resultado: 'Contestó', estado: 'Interesado', nombre: 'Lid Ana María', nota: 'Pidió info' },
    { fecha: HOY, canal: 'WhatsApp', resultado: 'Mensaje enviado', estado: 'Contactado' },
    { fecha: '2026-12-21', canal: 'Llamada', resultado: 'Contestó', estado: 'Respondió' },
  ];
  const s = g.estadisticasDelDia(registros, lista, HOY);
  assert.equal(s.llamadas, 2);
  assert.equal(s.whatsapps, 1);
  assert.equal(s.contestaron, 1);
  assert.equal(s.noContestaron, 1);
  assert.equal(s.interesados, 1);
  assert.equal(s.bloqueAsignado, 2);
  assert.equal(s.contactadosBloque, 1);
  assert.equal(s.pasanAlSiguiente, 1);
  assert.match(g.resumenSinIA(s), /Hiciste 2 llamadas/);
  assert.match(g.promptResumen(s), /- Ana \| Llamada \| Contestó \| estado: Interesado \| nota: Pidió info/);
  assert.doesNotMatch(g.promptResumen(s), /\+57/); // no se envían teléfonos a Gemini
});

test('primer nombre como en la pestaña Mensajes', () => {
  assert.equal(g.primerNombre('Lid Ferney Gal'), 'Ferney');
  assert.equal(g.primerNombre('DON luis Empresario'), 'Luis');
  assert.equal(g.primerNombre('gloria Platino Bogota'), 'Gloria');
});

test('teléfonos con clave de Colombia', () => {
  assert.equal(g.formatearTelefono('3203287498'), '+57 320 328 7498');
  assert.equal(g.formatearTelefono('+57 3203287498'), '+57 320 328 7498');
  assert.equal(g.formatearTelefono('+1 305 555 1234'), '+1 305 555 1234');
});

test('búsqueda sin tildes y por teléfono', () => {
  const lista = [
    contacto({ nombre: 'Martín Pereira', telefono: '+57 315 429 7918' }),
    contacto({ nombre: 'Gloria Bogotá' }),
  ];
  assert.equal(g.buscarEn(lista, 'martin').length, 1);
  assert.equal(g.buscarEn(lista, '4297918')[0].nombre, 'Martín Pereira');
  assert.equal(g.buscarEn(lista, 'BOGOTA')[0].nombre, 'Gloria Bogotá');
});

test('calificar: solo los que no tienen Acción, y marca fecha y bloque', () => {
  const lista = [
    contacto({ fila: 2, sno: '1', accion: 'Llamada', prioridad: 1 }),
    contacto({ fila: 3, sno: '2', prioridad: 5 }),
    contacto({ fila: 4, sno: '3', prioridad: 2 }),
    contacto({ fila: 5, sno: '4', estado: 'Interesado', prioridad: 0 }),
    contacto({ fila: 6, sno: '5', numeroEquivocado: true }),
  ];
  assert.deepEqual(g.porCalificar(lista).map((c) => c.sno), ['3', '2']);
  const r = g.calificar(lista[2], { marca: 'WhatsApp', calificacion: 'C', alBloqueDeHoy: true }, HOY);
  assert.deepEqual(r.cambios, { accion: 'WhatsApp', fechaAccion: HOY, calificacion: 'C', bloque: HOY });
  const r2 = g.calificar(contacto({ fechaAccion: '2026-12-03', calificacion: 'B' }), { marca: 'Llamada', calificacion: 'B' }, HOY);
  assert.deepEqual(r2.cambios, { accion: 'Llamada' });
  assert.throws(() => g.calificar(lista[1], { marca: 'Otro' }, HOY));
});

test('calificar excluye a quienes ya están en el negocio', () => {
  const n = (nombre, extra) => contacto({ nombre, segmento: 'Amigo / conocido', ...extra });
  assert.equal(g.esDelNegocio(n('Ana'), ''), false);
  assert.equal(g.esDelNegocio(n('Ana', { segmento: 'Líder / rango alto Gano' }), ''), true);
  assert.equal(g.esDelNegocio(n('Ana', { segmento: 'Socio / Red Gano Excel' }), ''), true);
  assert.equal(g.esDelNegocio(n('Ana'), 'rango; referido'), true);
  assert.equal(g.esDelNegocio(n('Ana'), 'socio/Gano; invitado'), true);
  assert.equal(g.esDelNegocio(n('Ana'), 'invitado; línea directa'), true);
  for (const nombre of ['Diamante Alba Vélez', 'Rosalba Platino Tulua', 'Osman GE Directo',
    'Laura Socia Manizales', 'Ganó Jorge Uriel', 'Michell Gano Directa Franci', 'Juan Correa Directo']) {
    assert.equal(g.esDelNegocio(n(nombre), ''), true, nombre);
  }
  for (const nombre of ['Gerardo Gómez', 'Socorro Pérez', 'Geraldine Ruiz', 'Germán Ganoza']) {
    assert.equal(g.esDelNegocio(n(nombre), 'invitado; interés explícito'), false, nombre);
  }
  const lista = [n('Diamante Pedro', { fila: 2 }), n('Marta Ruiz', { fila: 3 })];
  assert.deepEqual(g.porCalificar(lista).map((c) => c.nombre), ['Marta Ruiz']);
});

test('los descartados ("No agregar") no salen en bloques ni en calificar', () => {
  const lista = [contacto({ fila: 2, descartado: true, prioridad: 1 }), contacto({ fila: 3, prioridad: 2 })];
  assert.deepEqual(g.asignarBloques(lista, HOY, 5).map((x) => x.fila), [3]);
  assert.deepEqual(g.porCalificar(lista).map((c) => c.fila), [3]);
  const ayer = [contacto({ fila: 4, bloque: '2026-12-21', descartado: true })];
  assert.deepEqual(g.asignarBloques(ayer, HOY, 0), []);
  assert.equal(g.conCambios(lista[1], { descartado: 'Sí' }).descartado, true);
});

test('deshacer calificación solo devuelve campos válidos', () => {
  assert.deepEqual(g.valoresParaDeshacer({ accion: '', fechaAccion: '', calificacion: 'B', bloque: '2026-12-20' }),
    { accion: '', fechaAccion: '', calificacion: 'B', bloque: '2026-12-20' });
  assert.deepEqual(g.valoresParaDeshacer({ accion: '=BORRAR()', notas: 'x', estado: 'Inscrito' }), { accion: '' });
  assert.deepEqual(g.valoresParaDeshacer(null), {});
});

test('no interesado: estado, sin seguimiento y fuera del bloque', () => {
  const c = contacto({ notas: 'vieja', proximoSeguimiento: HOY, proximoPaso: 'Llamar', bloque: HOY });
  const ch = g.marcarNoInteresado(c, HOY);
  assert.equal(ch.estado, 'No interesado');
  assert.equal(ch.proximoSeguimiento, '');
  assert.equal(ch.bloque, '');
  assert.equal(ch.notas, 'vieja\n22/12 Marcado: No interesado');
  const n = g.conCambios(c, ch);
  assert.equal(g.esCandidato({ ...n, bloque: '' }, HOY), false);
  assert.deepEqual(g.asignarBloques([{ ...n, bloque: '2026-12-21' }], HOY, 0), []);
});

test('búsqueda por páginas sin repetir contactos', () => {
  const lista = [];
  for (let i = 0; i < 120; i++) lista.push(contacto({ fila: i + 2, sno: String(i), prioridad: i, nombre: 'Ana ' + i }));
  const p1 = g.buscarEn(lista, '', 50, 0);
  const p3 = g.buscarEn(lista, '', 50, 100);
  assert.equal(p1.length, 50);
  assert.equal(p3.length, 20);
  assert.equal(p1[0].nombre, 'Ana 0');
  assert.equal(p3[0].nombre, 'Ana 100');
});

test('memoria rápida: ida y vuelta y trozos de menos de 100 KB', () => {
  const lista = [];
  for (let i = 0; i < 3000; i++) {
    lista.push(contacto({ fila: i + 2, sno: String(i), nombre: 'Señora Peña ' + i,
      notas: 'ñ'.repeat(1000), numeroEquivocado: i % 7 === 0, prioridad: i }));
  }
  const trozos = g.partirEnTrozos(lista, 90000);
  assert.ok(trozos.length > 1);
  const vuelta = [];
  trozos.forEach((t) => {
    assert.ok(g.bytesUtf8(t.json) <= 90000);
    JSON.parse(t.json).forEach((a) => vuelta.push(g.deCache(a)));
    assert.equal(t.desde <= t.hasta, true);
  });
  assert.equal(vuelta.length, 3000);
  assert.equal(vuelta[10].nombre, 'Señora Peña 10');
  assert.equal(vuelta[7].numeroEquivocado, true);
  assert.equal(vuelta[5].fila, 7);
  assert.equal(vuelta[5].notas.length, 300); // en listas solo las últimas notas
});
