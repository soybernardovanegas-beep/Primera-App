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

test('reglas para los que no contestan: WhatsApp a las 3 llamadas, pausa a las 5', () => {
  const r3 = g.aplicarAccion(contacto({ estado: 'No contesta', noContesto: 2 }), { canal: 'llamada', resultado: 'no_contesto' }, HOY, '10:00');
  assert.match(r3.cambios.proximoPaso, /^Escribir por WhatsApp \(3/);
  assert.equal(r3.cambios.proximoSeguimiento, '2026-12-23');
  const r5 = g.aplicarAccion(contacto({ estado: 'No contesta', noContesto: 4 }), { canal: 'whatsapp', resultado: 'no_contesto' }, HOY, '10:00');
  assert.match(r5.cambios.proximoPaso, /^Pausa/);
  assert.equal(r5.cambios.proximoSeguimiento, '2027-01-21');
  const pausado = g.conCambios(contacto({ estado: 'No contesta', noContesto: 4 }), r5.cambios);
  assert.equal(g.enPausa(pausado, HOY), true);
  assert.equal(g.esCandidato({ ...pausado, bloque: '', ultimoContacto: '2026-12-01' }, '2027-01-02'), false);
  assert.equal(g.esCandidato({ ...pausado, bloque: '', ultimoContacto: '2026-12-01' }, '2027-01-22'), true);
  assert.match(g.sugerenciaPara(contacto({ estado: 'No contesta', noContesto: 3 }), HOY), /WhatsApp/);
  assert.equal(g.sugerenciaPara(contacto({ estado: 'No contesta', noContesto: 3, whatsapps: 1 }), HOY), '');
});

test('horario: mejor franja de 2 horas con al menos 5 llamadas', () => {
  const reg = (hora, resultado, sno = '1') => ({ canal: 'Llamada', hora, resultado, sno, fecha: HOY });
  const lista = [
    ...['09:10', '09:20', '10:05', '10:30', '10:45'].map((h) => reg(h, 'No contestó')),
    reg('18:05', 'Contestó', '7'), reg('18:40', 'Contestó'), reg('19:10', 'No contestó'),
    reg('19:20', 'Contestó'), reg('19:50', 'Contestó'),
  ];
  const h = g.horario(lista);
  assert.equal(h.mejor.desde, 18);
  assert.equal(h.mejor.hasta, 20);
  assert.equal(h.porHora[9].llamadas, 2);
  assert.equal(g.horario(lista.slice(0, 3)).mejor, null);
  assert.deepEqual(g.horasQueContesta(lista)['7'], [18]);
  assert.equal(g.contestaCerca([18], 19), true);
  assert.equal(g.contestaCerca([18], 21), false);
});

test('embudo, conversión, avance por día y semana', () => {
  const cs = [contacto({ estado: '', accion: 'Llamada' }), contacto({ estado: 'No contesta' }),
    contacto({ estado: 'Interesado' }), contacto({ estado: 'Inscrito' }), contacto({ estado: 'Número equivocado' })];
  const e = g.embudo(cs);
  assert.equal(e.pendientes, 1);
  assert.deepEqual(e.etapas.map((x) => x.contactos), [3, 2, 2, 1, 1]);
  const reg = [
    { fecha: HOY, canal: 'Llamada', resultado: 'Contestó', estado: 'Interesado' },
    { fecha: HOY, canal: 'Llamada', resultado: 'No contestó', estado: 'No contesta' },
    { fecha: '2026-12-21', canal: 'WhatsApp', resultado: 'Respondió', estado: 'Respondió' },
    { fecha: '2026-12-10', canal: 'Llamada', resultado: 'Contestó', estado: 'Respondió' },
  ];
  const c = g.conversion(reg);
  assert.deepEqual([c.llamadas, c.contestaron, c.interesadosLlamada, c.whatsapps, c.respondieron], [3, 2, 1, 1, 1]);
  const d = g.porDia(reg, HOY, 3);
  assert.deepEqual(d.map((x) => [x.fecha, x.contactos, x.conversaciones]),
    [[HOY, 2, 1], ['2026-12-21', 1, 1], ['2026-12-20', 0, 0]]);
  const w = g.resumenSemana(reg, HOY);
  assert.deepEqual([w.diasActivos, w.llamadas, w.whatsapps, w.contestaron, w.interesados], [2, 2, 1, 2, 1]);
  assert.match(g.promptResumen({ ...g.estadisticasDelDia(reg, cs, HOY), semana: w }), /Semana \(2026-12-16 a 2026-12-22\)/);
});

test('citas: valida y deja el contacto agendado', () => {
  const ch = g.agendar(contacto({ notas: '' }), '2026-12-24', '18:30', HOY);
  assert.equal(ch.cita, '2026-12-24 18:30');
  assert.equal(ch.estado, 'Agendado');
  assert.equal(ch.proximoSeguimiento, '2026-12-24');
  assert.equal(ch.proximoPaso, 'Cita 24/12 18:30');
  assert.throws(() => g.validarCita('24/12/2026', '18:30'));
  assert.throws(() => g.validarCita('2026-12-24', '25:00'));
});

test('Gemini para calificar: sin teléfonos y respuesta validada', () => {
  const p = g.promptCalificar(contacto({ nombre: 'Ana María Ruiz', notas: 'Llamar al +57 310 123 4567 o 3101234567' }), 'interés explícito', '');
  assert.match(p, /Primer nombre: Ana/);
  assert.doesNotMatch(p, /310/);
  assert.doesNotMatch(p, /Ruiz/);
  assert.deepEqual(g.leerSugerencia('```json\n{"calificacion":"b","canal":"whatsapp","mensaje":"Hola Ana","razon":"x"}\n```'),
    { calificacion: 'B', canal: 'WhatsApp', mensaje: 'Hola Ana', razon: 'x' });
  assert.equal(g.leerSugerencia('{"calificacion":"Z"}').calificacion, '');
  assert.throws(() => g.leerSugerencia('no es json'));
  assert.deepEqual(g.mensajesPorSituacion({ 'Otro': 'x', 'Situación: No contestó': 'y' }), { 'No contestó': 'y' });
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

test('nota por voz: el prompt y lo que devuelve Gemini se validan', () => {
  const c = contacto({ nombre: 'Lid Pedro Gómez', estado: 'No contesta' });
  const p = g.promptNota(c, 'Contestó, dijo que lo llame el viernes al 3201112233', 'llamada', '2026-12-23');
  assert.match(p, /miércoles 2026-12-23/);
  assert.match(p, /Pedro/);
  assert.doesNotMatch(p, /3201112233/);
  const n = g.leerNota('```json\n{"resultado":"contesto","estado":"Interesado","nota":"Le interesa el café","proximaFecha":"2026-12-25","proximoPaso":"Llamar"}\n```', 'llamada', '2026-12-23');
  assert.deepEqual(n, { cita: '', resultado: 'contesto', estado: 'Interesado', nota: 'Le interesa el café', proximaFecha: '2026-12-25', proximoPaso: 'Llamar' });
  // Resultado de otro canal, estado sin contestar y fecha pasada se descartan.
  const malo = g.leerNota('{"resultado":"enviado","estado":"Inscrito","proximaFecha":"2026-01-01"}', 'llamada', '2026-12-23');
  assert.equal(malo.resultado, '');
  assert.equal(malo.estado, '');
  assert.equal(malo.proximaFecha, '');
  assert.throws(() => g.leerNota('no es json', 'llamada', '2026-12-23'));
});

test('sin conexión: la fecha original solo vale de los últimos 7 días', () => {
  assert.equal(g.fechaOriginal('2026-12-20', '2026-12-23'), '2026-12-20');
  assert.equal(g.fechaOriginal('2026-12-01', '2026-12-23'), '2026-12-23');
  assert.equal(g.fechaOriginal('2026-12-24', '2026-12-23'), '2026-12-23');
  assert.equal(g.fechaOriginal('', '2026-12-23'), '2026-12-23');
});

test('eventos: asistir deja el seguimiento del día siguiente', () => {
  const ev = { nombre: 'Presentación Zoom', fecha: '2026-12-20 19:00' };
  const c = contacto({ estado: 'Respondió', notas: 'x' });
  const a = g.cambiosPorInvitado(c, ev, 'Asistió', '2026-12-23');
  // Evento de hace días: la secuencia empieza hoy (día 1 = mañana).
  assert.equal(a.secuencia, '2026-12-23');
  assert.equal(a.proximoSeguimiento, '2026-12-24');
  assert.equal(a.estado, 'Interesado');
  assert.equal(a.proximoPaso, 'Presentación día 1: resolver dudas');
  assert.match(a.notas, /^x\n23\/12 Evento "Presentación Zoom": Asistió\n23\/12 Asistió a "Presentación Zoom": empieza/);
  const ayer = g.cambiosPorInvitado(c, { nombre: 'X', fecha: '2026-12-22 19:00' }, 'Asistió', '2026-12-23');
  assert.equal(ayer.secuencia, '2026-12-22');
  assert.equal(ayer.proximoSeguimiento, '2026-12-23'); // día 1 = hoy
  const agendado = g.cambiosPorInvitado(contacto({ estado: 'Agendado' }), ev, 'Asistió', '2026-12-23');
  assert.equal(agendado.estado, undefined); // no baja de nivel
  const conf = g.cambiosPorInvitado(c, ev, 'Confirmó', '2026-12-23');
  assert.equal(conf.proximoSeguimiento, undefined);
  assert.throws(() => g.cambiosPorInvitado(c, ev, 'Otro', '2026-12-23'));
  assert.deepEqual(g.contarInvitados([{ estado: 'Invitado' }, { estado: 'Asistió' }, { estado: 'Asistió' }]),
    { total: 3, Invitado: 1, 'Confirmó': 0, 'Asistió': 2, 'No asistió': 0 });
});

test('limpieza: duplicados, incompletos, sin formato y sin nombre', () => {
  const lista = [
    contacto({ sno: '1', telefono: '3201112233' }),
    contacto({ sno: '2', telefono: '+57 320 111 2233' }),
    contacto({ sno: '3', telefono: '32011' }),
    contacto({ sno: '4', telefono: '+57 300 555 6677' }),
    contacto({ sno: '5', nombre: '', telefono: '3105556677' }),
    contacto({ sno: '6', telefono: '3001234567', descartado: true }),
  ];
  const p = g.problemasDeLimpieza(lista);
  assert.deepEqual(p.duplicados.map((d) => d.contactos.map((c) => c.sno)), [['1', '2']]);
  assert.deepEqual(p.incompletos.map((c) => c.sno), ['3']);
  assert.deepEqual(p.sinFormato.map((c) => c.sno), ['1', '5']);
  assert.deepEqual(p.sinNombre.map((c) => c.sno), ['5']);
  const ign = g.problemasDeLimpieza(lista, { 'd:3201112233': true, 'i:3': true });
  assert.equal(ign.duplicados.length, 0);
  assert.equal(ign.incompletos.length, 0);
});

test('limpieza: unir duplicados junta notas y conteos', () => {
  const a = contacto({ sno: '1', notas: 'Nota A', llamadas: 2, ultimoContacto: '2026-12-01', ciudad: '' });
  const b = contacto({ sno: '2', nombre: 'Ana B', notas: 'Nota B', llamadas: 1, whatsapps: 3, ultimoContacto: '2026-12-10', ciudad: 'Pereira' });
  const u = g.unirContactos(a, [b]);
  assert.equal(u.notas, 'Nota A\n[Unido de Ana B (SNo 2)]\nNota B');
  assert.equal(u.llamadas, 3);
  assert.equal(u.whatsapps, 3);
  assert.equal(u.ultimoContacto, '2026-12-10');
  assert.equal(u.ciudad, 'Pereira');
});

test('cumpleaños: formato y próximos', () => {
  assert.equal(g.normalizarCumple('5/3'), '05/03');
  assert.equal(g.normalizarCumple('29-02'), '29/02');
  assert.equal(g.normalizarCumple('31/04'), '');
  assert.equal(g.normalizarCumple('hola'), '');
  const lista = [contacto({ nombre: 'Ana', cumple: '23/12' }), contacto({ nombre: 'Beto', cumple: '25/12' }),
    contacto({ nombre: 'Caro', cumple: '02/01' }), contacto({ nombre: 'Dani', cumple: '10/02' }),
    contacto({ nombre: 'Eva', cumple: '23/12', descartado: true })];
  const p = g.proximosCumples(lista, '2026-12-23', 10);
  assert.deepEqual(p.map((x) => [x.c.nombre, x.dias]), [['Ana', 0], ['Beto', 2], ['Caro', 10]]);
});

test('etiquetas: limpias, contadas y buscables con #', () => {
  assert.equal(g.normalizarEtiquetas([' Café ', 'cafe', 'Salud,mamá', '', '#ingresos']), 'Café, Salud mamá, ingresos');
  const lista = [contacto({ nombre: 'Ana', etiquetas: 'Café, salud' }), contacto({ nombre: 'Beto', etiquetas: 'café' }),
    contacto({ nombre: 'Caro', etiquetas: '' })];
  assert.deepEqual(g.contarEtiquetas(lista), [{ etiqueta: 'Café', contactos: 2 }, { etiqueta: 'salud', contactos: 1 }]);
  assert.deepEqual(g.coincidencias(lista, '#cafe').map((c) => c.nombre), ['Ana', 'Beto']);
  assert.deepEqual(g.coincidencias(lista, 'salud').map((c) => c.nombre), ['Ana']);
});

test('secuencia después de la presentación: días 1, 3 y 7', () => {
  const c = contacto({ estado: 'Respondió', notas: '' });
  const ini = g.iniciarSecuencia(c, '2026-12-23', '2026-12-23');
  assert.equal(ini.proximoSeguimiento, '2026-12-24');
  assert.equal(ini.proximoPaso, 'Presentación día 1: resolver dudas');
  assert.equal(ini.estado, 'Interesado');
  const enSec = contacto({ secuencia: '2026-12-23', estado: 'Interesado' });
  let cambios = { estado: 'Interesado', proximoSeguimiento: 'x', proximoPaso: 'x' };
  g.avanzarSecuencia(enSec, cambios, 'contesto', '2026-12-24', false);
  assert.equal(cambios.proximoSeguimiento, '2026-12-26');
  assert.equal(cambios.proximoPaso, 'Presentación día 3: compartir un testimonio');
  cambios = { estado: 'Interesado', proximoSeguimiento: 'x' };
  g.avanzarSecuencia(enSec, cambios, 'contesto', '2026-12-30', false);
  assert.equal(cambios.secuencia, ''); // terminó
  cambios = { estado: 'No contesta', proximoSeguimiento: 'mañana' };
  g.avanzarSecuencia(enSec, cambios, 'no_contesto', '2026-12-24', false);
  assert.equal(cambios.proximoSeguimiento, 'mañana'); // se queda en el paso
  cambios = { estado: 'Inscrito' };
  g.avanzarSecuencia(enSec, cambios, 'contesto', '2026-12-24', false);
  assert.equal(cambios.secuencia, '');
  cambios = { estado: 'Interesado', proximoSeguimiento: 'elegida' };
  g.avanzarSecuencia(enSec, cambios, 'contesto', '2026-12-24', true);
  assert.equal(cambios.proximoSeguimiento, 'elegida'); // fecha elegida a mano manda
});

test('calificación automática', () => {
  assert.equal(g.calificacionAuto({ calificacion: 'C' }, 'Interesado', 0, 'contesto'), 'A');
  assert.equal(g.calificacionAuto({ calificacion: 'A' }, 'Agendado', 0, 'contesto'), '');
  assert.equal(g.calificacionAuto({ calificacion: 'A' }, 'No interesado', 0, 'respondio'), 'D');
  assert.equal(g.calificacionAuto({ calificacion: 'D' }, 'Respondió', 0, 'contesto'), 'B');
  assert.equal(g.calificacionAuto({ calificacion: 'A' }, 'Respondió', 0, 'contesto'), '');
  assert.equal(g.calificacionAuto({ calificacion: 'A' }, 'No contesta', 3, 'no_contesto'), 'B');
  assert.equal(g.calificacionAuto({ calificacion: 'B' }, 'No contesta', 4, 'no_contesto'), '');
  assert.equal(g.calificacionAuto({ calificacion: 'C' }, 'No contesta', 5, 'no_contesto'), 'D');
  assert.equal(g.calificacionAuto({ calificacion: 'D' }, 'No contesta', 5, 'no_contesto'), '');
});

test('resumen de persona sin teléfonos', () => {
  const c = contacto({ nombre: 'Lid Ana Ruiz', notas: 'llamar al 3201112233', etiquetas: 'café' });
  const p = g.promptPersona(c, [{ fecha: '2026-12-20', canal: 'Llamada', resultado: 'Contestó', estado: 'Interesado', nota: 'quiere café' }], 'interés');
  assert.match(p, /Primer nombre: Ana/);
  assert.match(p, /quiere café/);
  assert.doesNotMatch(p, /3201112233|Ruiz/);
});

test('ventas: totales del mes', () => {
  assert.equal(g.valorNumero('$ 1.250.000'), 1250000);
  assert.equal(g.valorNumero(85000), 85000);
  assert.equal(g.mesAnterior('2026-01', 1), '2025-12');
  const v = [
    { fecha: '2026-12-02', tipo: 'Venta', valor: 100000 }, { fecha: '2026-12-10', tipo: 'Venta', valor: 50000 },
    { fecha: '2026-12-15', tipo: 'Comisión', valor: 30000 }, { fecha: '2026-12-20', tipo: 'Inscripción', valor: 0 },
    { fecha: '2026-11-30', tipo: 'Venta', valor: 999 },
  ];
  assert.deepEqual(g.resumenVentas(v, '2026-12'),
    { mes: '2026-12', ventas: 150000, comisiones: 30000, inscripciones: 1, numeroVentas: 2, ingresos: 180000 });
});

test('importar del celular: formato, sin repetir y con SNo', () => {
  const r = g.filasImportadas([
    { nombre: ' Ana  Ruiz ', telefono: '320 111 2233', otros: ['3201112233', '6012223344'] },
    { nombre: 'Ana otra vez', telefono: '+57 320 111 2233' },
    { nombre: 'Ya estaba', telefono: '3009998877' },
    { nombre: 'Sin número', telefono: '123' },
    { nombre: '', telefono: '3157778899', email: 'x@y.co' },
  ], { '3009998877': true }, 41, '2026-12-24');
  assert.equal(r.filas.length, 2);
  assert.equal(r.repetidos, 2);
  assert.equal(r.sinNumero, 1);
  const [a, b] = r.filas;
  assert.equal(a.length, 21); // A..U
  assert.equal(a[4], 'Ana Ruiz');
  assert.equal(a[5], '+57 320 111 2233');
  assert.equal(a[6], '6012223344');
  assert.equal(a[3], 'Contactos del celular');
  assert.equal(a[13], 'https://wa.me/573201112233');
  assert.equal(a[14], '41');
  assert.equal(a[17], 'Pendiente');
  assert.equal(b[4], '+57 315 777 8899'); // sin nombre: el número
  assert.equal(b[9], 'x@y.co');
  assert.equal(b[14], '42');
});

test('interesados por rescatar', () => {
  const base = { estado: 'Interesado', ultimoContacto: '2026-12-01', proximoSeguimiento: '', cita: '', secuencia: '', fechaContesto: '' };
  const r = g.interesadosOlvidados([
    { ...base, nombre: 'Viejo' },
    { ...base, nombre: 'Reciente', ultimoContacto: '2026-12-20' },
    { ...base, nombre: 'Con seguimiento futuro', proximoSeguimiento: '2026-12-28' },
    { ...base, nombre: 'Pendiente', estado: 'Pendiente' },
    { ...base, nombre: 'Vio presentación', estado: 'Respondió', secuencia: '2026-12-05', ultimoContacto: '2026-12-06' },
    { ...base, nombre: 'Equivocado', numeroEquivocado: true },
  ], '2026-12-24', 14);
  assert.deepEqual(r.map((x) => x.c.nombre), ['Vio presentación', 'Viejo']);
  assert.equal(r[1].dias, 23);
});

test('plan de arranque', () => {
  const e = g.estadoArranque({ sno: '7', nombre: 'Ana', inicio: '2026-12-10', hechos: ['2026-12-10', '', '', '', ''] }, '2026-12-24');
  assert.equal(e.pasos[1].vence, '2026-12-12');
  assert.equal(e.siguiente.nombre, 'Primer pedido');
  assert.equal(e.siguiente.atraso, 12);
  assert.equal(e.vencido, true);
  assert.equal(e.hechos, 1);
  const listo = g.estadoArranque({ sno: '8', nombre: 'B', inicio: '2026-12-24', hechos: ['2026-12-24'] }, '2026-12-24');
  assert.equal(listo.vencido, false);
  assert.equal(listo.siguiente.vence, '2026-12-26');
});

test('números del mes y tema del día', () => {
  const reg = [
    { fecha: '2026-12-02', canal: 'Llamada', resultado: 'Contestó', estado: 'Interesado', sno: '1' },
    { fecha: '2026-12-03', canal: 'WhatsApp', resultado: 'Respondió', estado: 'Interesado', sno: '1' },
    { fecha: '2026-12-03', canal: 'Llamada', resultado: 'No contestó', estado: 'No contesta', sno: '2' },
    { fecha: '2026-12-05', canal: 'Llamada', resultado: 'Contestó', estado: 'Inscrito', sno: '3' },
    { fecha: '2026-11-30', canal: 'Llamada', resultado: 'Contestó', estado: 'Interesado', sno: '4' },
  ];
  const ventas = [{ fecha: '2026-12-04', tipo: 'Venta', valor: 85000 }, { fecha: '2026-12-09', tipo: 'Comisión', valor: 20000 }];
  const n = g.numerosPeriodo(reg, ventas, [{ secuencia: '2026-12-04' }, { secuencia: '' }], '2026-12-01', g.finDeMes('2026-12'));
  assert.equal(n.hasta, '2026-12-31');
  assert.equal(n.contactos, 4);
  assert.equal(n.llamadas, 3);
  assert.equal(n.conversaciones, 3);
  assert.equal(n.interesados, 1);
  assert.equal(n.inscritos, 1);
  assert.equal(n.presentaciones, 1);
  assert.equal(n.ventas, 85000);
  assert.equal(n.comisiones, 20000);
  assert.equal(n.diasActivos, 3);
  assert.equal(g.finDeMes('2027-02'), '2027-02-28');
  assert.notEqual(g.temaDelDia('2026-12-24'), g.temaDelDia('2026-12-25'));
  assert.equal(g.temaDelDia('2026-12-24', 1), g.temaDelDia('2026-12-25'));
  assert.match(g.promptEstado('x'), /NO prometas curas/);
});

test('termómetro de cierre', () => {
  const base = { estado: 'Pendiente', ultimoContacto: '', fechaContesto: '', secuencia: '', cita: '', noContesto: 0 };
  const hoy = '2026-12-24';
  const caliente = g.temperatura({ ...base, estado: 'Agendado', ultimoContacto: '2026-12-23', secuencia: '2026-12-20', cita: '2026-12-27 18:00' }, hoy, '');
  assert.equal(caliente, 100);
  assert.equal(g.nivelTemperatura(caliente), 'caliente');
  const tibio = g.temperatura({ ...base, estado: 'Interesado', ultimoContacto: '2026-12-14' }, hoy, '');
  assert.equal(tibio, 21); // 35 - 14
  assert.equal(g.temperatura({ ...base, estado: 'Interesado', ultimoContacto: '2026-12-14' }, hoy, '2026-12-23'), 41);
  assert.equal(g.temperatura({ ...base, estado: 'No contesta', ultimoContacto: '2026-12-24', noContesto: 4 }, hoy, ''), 0);
  assert.equal(g.temperatura({ ...base, estado: 'Inscrito' }, hoy, ''), null);
  assert.equal(g.nivelTemperatura(30), 'tibio');
  assert.equal(g.nivelTemperatura(5), 'frío');
});

test('segunda oportunidad', () => {
  const base = { estado: 'No interesado', ultimoContacto: '2026-09-01', fechaContesto: '', proximoSeguimiento: '', etiquetas: '' };
  const r = g.segundaOportunidad([
    { ...base, nombre: 'Viejo' },
    { ...base, nombre: 'Reciente', ultimoContacto: '2026-11-01' },
    { ...base, nombre: 'No volver', etiquetas: 'café, No volver' },
    { ...base, nombre: 'Interesado', estado: 'Interesado' },
    { ...base, nombre: 'Más viejo', ultimoContacto: '2026-06-01' },
  ], '2026-12-24', 90);
  assert.deepEqual(r.map((x) => x.c.nombre), ['Viejo', 'Más viejo']);
  assert.equal(r[0].dias, 114);
});

test('pregúntale a tu hoja: filtros', () => {
  const hoy = '2026-12-24';
  const cs = [
    { sno: '1', nombre: 'Ana', ciudad: 'Pereira', estado: 'Interesado', calificacion: 'A', ultimoContacto: '2026-12-01', etiquetas: 'café', segmento: 'Referido', notas: '', proximoPaso: '' },
    { sno: '2', nombre: 'Beto', ciudad: 'Pereira', estado: 'Pendiente', calificacion: 'B', ultimoContacto: '', etiquetas: '', segmento: 'Otro', notas: '', proximoPaso: '' },
    { sno: '3', nombre: 'Caro', ciudad: 'Bogotá', estado: 'Respondió', calificacion: 'A', ultimoContacto: '2026-12-22', secuencia: '2026-12-20', etiquetas: '', segmento: 'Otro', notas: 'quiere ingresos', proximoPaso: '' },
    { sno: '4', nombre: 'Dani', ciudad: 'pereira', estado: 'Interesado', descartado: true, etiquetas: '', segmento: '', notas: '', proximoPaso: '' },
  ];
  const nombres = (f) => g.aplicarPregunta(cs, [], f, hoy).contactos.map((c) => c.nombre);
  assert.deepEqual(nombres({ ciudad: 'pereira', nuncaContactado: true }), ['Beto']);
  assert.deepEqual(nombres({ ciudad: 'Pereira', estado: ['Interesado'] }), ['Ana']);
  assert.deepEqual(nombres({ vioPresentacion: true }), ['Caro']);
  assert.deepEqual(nombres({ etiqueta: '#Café' }), ['Ana']);
  assert.deepEqual(nombres({ texto: 'ingresos' }), ['Caro']);
  assert.deepEqual(nombres({ sinContactoDias: 14, calificacion: ['a'] }), ['Ana']);
  assert.deepEqual(nombres({ desde: '2026-12-15', orden: 'reciente' }), ['Caro']);
  const reg = [
    { fecha: '2026-11-03', sno: '1', canal: 'Llamada', resultado: 'Contestó', estado: 'Interesado' },
    { fecha: '2026-11-20', sno: '3', canal: 'WhatsApp', resultado: 'Respondió', estado: 'Interesado' },
    { fecha: '2026-12-02', sno: '2', canal: 'Llamada', resultado: 'No contestó', estado: 'No contesta' },
  ];
  const r = g.aplicarPregunta(cs, reg, { fuente: 'registros', desde: '2026-11-01', hasta: '2026-11-30', estado: ['Interesado'] }, hoy);
  assert.equal(r.registros, 2);
  assert.deepEqual(r.contactos.map((c) => c.nombre).sort(), ['Ana', 'Caro']);
  const p = g.promptPregunta('¿a quién de Pereira no he llamado?', hoy, ['Referido']);
  assert.match(p, /Pereira/);
  assert.match(p, /Referido/);
});

test('semanas, correo semanal y página del video', () => {
  const reg = [{ fecha: '2026-12-21', canal: 'Llamada', resultado: 'Contestó' }, { fecha: '2026-12-14', canal: 'Llamada', resultado: 'No contestó' }];
  const s = g.porSemana(reg, '2026-12-24', 3);
  assert.deepEqual(s.map((x) => [x.semana, x.contactos, x.conversaciones]), [['07/12', 0, 0], ['14/12', 1, 0], ['21/12', 1, 1]]);
  const n = (x) => ({ desde: '2026-12-21', hasta: '2026-12-27', contactos: x, conversaciones: 1, interesados: 0, citas: 0, presentaciones: 0, inscritos: 1, numeroVentas: 0, diasActivos: 2 });
  const m = g.correoResumenSemanal({ semana: n(40), anterior: n(30), rescatar: 2, segunda: 0, arranque: [{ nombre: 'Ana', paso: 'Primer pedido' }], cumples: [], calientes: ['Caro <b>'], enlace: 'https://docs.google.com/x' });
  assert.equal(m.asunto, 'Tu semana en Mi Red: 40 contactos, 1 inscritos');
  assert.match(m.html, /40<\/b> ⬆️/);
  assert.match(m.html, /Caro &lt;b&gt;/);
  assert.match(m.texto, /Arranque de Ana: Primer pedido/);
  const h = g.htmlVideo('Ana "<x>', 'https://youtu.be/abc?a=1&b=2', 'abc123');
  assert.match(h, /Hola Ana &quot;&lt;x&gt;/);
  assert.match(h, /href="https:\/\/youtu.be\/abc\?a=1&amp;b=2"/);
  assert.match(h, /registrarVideo\("abc123"\)/);
});

test('registro: solo se leen las filas desde la fecha pedida', () => {
  const f = ['2026-09-01', '', '2026-12-01', '2026-11-30', '2026-12-20'];
  assert.equal(g.primeraDesde(f, '2026-12-01'), 2);
  assert.equal(g.primeraDesde(f, '2026-01-01'), 0);
  assert.equal(g.primeraDesde(f, '2027-01-01'), -1);
});

test('Gemini: errores explicados y sin pensar en flash', () => {
  assert.match(g.explicarErrorGemini(400, JSON.stringify({ error: { message: 'API key not valid. Please pass a valid API key.' } }), 'gemini-2.5-flash'), /clave de Gemini no es válida/);
  assert.match(g.explicarErrorGemini(429, '{"error":{"message":"Resource exhausted"}}', 'x'), /cuota/);
  assert.match(g.explicarErrorGemini(404, '{"error":{"message":"models/x is not found"}}', 'gemini-9'), /gemini-9/);
  assert.deepEqual(g.configGemini({ temperature: 0, json: true }, 'gemini-2.5-flash').thinkingConfig, { thinkingBudget: 0 });
  assert.equal(g.configGemini({ temperature: 0 }, 'gemini-2.5-pro').thinkingConfig, undefined);
});

test('Gemini: elige un modelo flash estable de la lista de la clave', () => {
  const gc = ['generateContent'];
  const lista = [
    { name: 'models/gemini-2.0-flash', supportedGenerationMethods: gc },
    { name: 'models/gemini-3-flash-preview', supportedGenerationMethods: gc },
    { name: 'models/gemini-3-flash', supportedGenerationMethods: gc },
    { name: 'models/gemini-3-flash-lite', supportedGenerationMethods: gc },
    { name: 'models/gemini-3-pro', supportedGenerationMethods: gc },
    { name: 'models/gemini-3-flash-image', supportedGenerationMethods: gc },
    { name: 'models/text-embedding-004', supportedGenerationMethods: ['embedContent'] }
  ];
  assert.equal(g.elegirModeloGemini(lista), 'gemini-3-flash');
  assert.equal(g.elegirModeloGemini([{ name: 'models/gemini-3-pro', supportedGenerationMethods: gc }]), 'gemini-3-pro');
  assert.equal(g.elegirModeloGemini([]), '');
});

test('socios: buscar por nombre, pasos y producción', () => {
  const socios = [
    { id: 'S1', nombre: 'Andrés Gómez' }, { id: 'S2', nombre: 'Andrea Ruiz' }, { id: 'S3', nombre: 'Andrés Pérez' },
    { id: 'S4', nombre: 'Lucía Mora' },
  ];
  assert.deepEqual(g.buscarSocios(socios, 'lucia').map((s) => s.id), ['S4']);
  assert.deepEqual(g.buscarSocios(socios, 'andres').map((s) => s.id), ['S1', 'S3']);
  assert.deepEqual(g.buscarSocios(socios, 'Andres Gomez').map((s) => s.id), ['S1']);
  assert.deepEqual(g.buscarSocios(socios, 'andrea').map((s) => s.id), ['S2']);
  assert.deepEqual(g.buscarSocios(socios, 'pedro'), []);
  // Presentado el 3 de enero: día 1 es el 4; si ya pasó todo, pedir la decisión hoy.
  assert.deepEqual(g.pasoSeguimientoSocio('2027-01-03', '2027-01-02'), { fecha: '2027-01-04', paso: 'Presentación día 1: resolver dudas' });
  assert.deepEqual(g.pasoSeguimientoSocio('2027-01-03', '2027-01-05'), { fecha: '2027-01-06', paso: 'Presentación día 3: compartir un testimonio' });
  assert.deepEqual(g.pasoSeguimientoSocio('2026-11-01', '2026-12-24'), { fecha: '2026-12-24', paso: 'Pedir la decisión' });
  const prod = [
    { socioId: 'S1', fecha: '2026-12-02', tipo: 'Puntos', cantidad: 120, valor: 0 },
    { socioId: 'S1', fecha: '2026-12-10', tipo: 'Venta', cantidad: 3, valor: 450000 },
    { socioId: 'S1', fecha: '2026-12-11', tipo: 'Inscripción', cantidad: 1, valor: 0 },
    { socioId: 'S1', fecha: '2026-11-20', tipo: 'Puntos', cantidad: 80, valor: 0 },
  ];
  assert.deepEqual(g.resumenProduccion(prod, '2026-12'), { puntos: 120, ventas: 450000, unidades: 3, inscripciones: 1, registros: 3 });
  const seg = [
    { socioId: 'S1', estado: 'Presentado', proximo: '2026-12-24', creado: '2026-12-20' },
    { socioId: 'S1', estado: 'Interesado', proximo: '2026-12-30', creado: '2026-12-20' },
    { socioId: 'S1', estado: 'Inscrito', proximo: '', creado: '2026-12-01' },
  ];
  const r = g.resumenSocio({ id: 'S1', meta: 200 }, seg, prod, '2026-12-24');
  assert.equal(r.paraHoy, 1);
  assert.equal(r.activos, 2);
  assert.equal(r.inscritos, 1);
  assert.equal(r.avanceMeta, 60);
  assert.equal(r.mesAnterior.puntos, 80);
  assert.equal(r.ultimaActividad, '2026-12-20');
});

test('socios: la instrucción de Gemini se valida y los teléfonos no salen', () => {
  const t = g.quitarTelefonos('agrega a Carlos 300 123 4567 y Andrea, seguimientos de andres');
  assert.equal(t.texto, 'agrega a Carlos [T1] y Andrea, seguimientos de andres');
  assert.deepEqual(t.telefonos, ['300 123 4567']);
  const p = g.promptSocios(t.texto, '2026-12-24');
  assert.ok(!/300 123/.test(p));
  const socios = [{ id: 'S1', nombre: 'Andrés Gómez' }, { id: 'S2', nombre: 'Lucía Mora' }];
  const plan = g.leerPlanSocios(JSON.stringify({ acciones: [
    { tipo: 'seguimientos', socio: 'Andrés', personas: [{ nombre: 'Carlos', telefono: '[T1]' }, { nombre: 'Andrea', telefono: '' }, 'Julián'], fecha: '2027-01-03', estado: '', nota: '' },
    { tipo: 'produccion', socio: 'Lucía', produccionTipo: 'Puntos', cantidad: 150, valor: 0, fecha: '' },
    { tipo: 'produccion', socio: 'Pedro', produccionTipo: 'Venta', cantidad: 2, valor: 300000, fecha: '2026-12-23' },
    { tipo: 'produccion', socio: 'Lucía', produccionTipo: 'Otro', cantidad: 1 },
  ] }), '2026-12-24', socios, t.telefonos);
  assert.equal(plan.acciones.length, 3);
  const a = plan.acciones[0];
  assert.equal(a.socioId, 'S1');
  assert.equal(a.estado, 'Presentado');
  assert.deepEqual(a.personas.map((x) => x.nombre), ['Carlos', 'Andrea', 'Julián']);
  assert.equal(a.personas[0].telefono, '+57 300 123 4567');
  assert.equal(plan.acciones[1].socioId, 'S2');
  assert.equal(plan.acciones[1].fecha, '2026-12-24');
  assert.equal(plan.acciones[2].socioNuevo, true);
  assert.ok(plan.avisos.some((m) => /Pedro/.test(m)));
  assert.throws(() => g.leerPlanSocios('{"acciones":[]}', '2026-12-24', socios, []), /No encontré/);
  assert.throws(() => g.leerPlanSocios('nada', '2026-12-24', socios, []), /No entendí/);
});

test('socios de segunda generación y competencia', () => {
  const socios = [
    { id: 'S1', nombre: 'Andrés', socioDe: '' }, { id: 'S2', nombre: 'Pedro', socioDe: 'S1' },
    { id: 'S3', nombre: 'Luisa', socioDe: 'S2' }, { id: 'S4', nombre: 'Marta', socioDe: '' },
  ];
  assert.deepEqual(g.equipoDe(socios, 'S1'), ['S2', 'S3']);
  assert.deepEqual(g.equipoDe(socios, 'S4'), []);
  assert.equal(g.haceCirculo(socios, 'S1', 'S3'), true);
  assert.equal(g.haceCirculo(socios, 'S1', 'S1'), true);
  assert.equal(g.haceCirculo(socios, 'S3', 'S4'), false);
  assert.equal(g.haceCirculo(socios, 'S1', ''), false);
  const prod = [
    { socioId: 'S1', fecha: '2026-12-05', tipo: 'Puntos', cantidad: 100 },
    { socioId: 'S2', fecha: '2026-12-06', tipo: 'Inscripción', cantidad: 1 },
    { socioId: 'S2', fecha: '2026-11-06', tipo: 'Puntos', cantidad: 500 },
  ];
  const seg = [
    { socioId: 'S2', estado: 'Inscrito', creado: '2026-11-20', actualizado: '2026-12-10' },
    { socioId: 'S2', estado: 'Presentado', creado: '2026-12-11', actualizado: '2026-12-11' },
    { socioId: 'S1', estado: 'Presentado', creado: '2026-11-01', actualizado: '2026-11-02' },
  ];
  const t = g.tablaCompetencia(socios, seg, prod, '2026-12');
  const pedro = t.find((x) => x.id === 'S2');
  assert.equal(pedro.inscritos, 2);
  assert.equal(pedro.seguimientos, 2);
  assert.equal(pedro.nuevos, 1);
  assert.equal(pedro.puntos, 0);
  assert.equal(t.find((x) => x.id === 'S1').puntos, 100);
  assert.equal(t.find((x) => x.id === 'S1').seguimientos, 0);
});

test('plan de rango', () => {
  assert.equal(g.diasRestantesMes('2026-12-25'), 7);
  assert.equal(g.diasRestantesMes('2027-02-01'), 28);
  const socios = [
    { id: 'S1', nombre: 'Andrés', puntos: 120, directo: true },
    { id: 'S2', nombre: 'Pedro', puntos: 40, directo: false },
    { id: 'S3', nombre: 'Marta', puntos: 60, directo: true },
    { id: 'S4', nombre: 'Lucía', puntos: 0, directo: true },
  ];
  const p = g.planRango({ personal: 100, grupo: 1000, activos: 3, umbral: 100 }, 50, socios, '2026-12-10');
  assert.equal(p.grupo, 270);
  assert.equal(p.activos, 1);
  assert.deepEqual(p.faltan, { personal: 50, grupo: 730, activos: 2 });
  assert.equal(p.diasRestantes, 22);
  assert.equal(p.semanasRestantes, 4);
  assert.deepEqual(p.porSemana, { personal: 13, grupo: 183 });
  assert.equal(p.cumple, false);
  assert.deepEqual(p.aportes.map((a) => a.nombre), ['Andrés', 'Marta', 'Pedro']);
  assert.equal(p.aportes[0].porcentaje, 44);
  assert.deepEqual(p.cercaDeActivo.map((a) => [a.nombre, a.faltan]), [['Marta', 40], ['Lucía', 100]]);
  const ok = g.planRango({ personal: 50, grupo: 200, activos: 1, umbral: 100 }, 50, socios, '2026-12-10');
  assert.equal(ok.cumple, true);
  assert.equal(g.planRango({}, 0, [], '2026-12-10').cumple, false);
});

test('recompra de clientes', () => {
  const ventas = [
    { fila: 2, fecha: '2026-11-20', tipo: 'Venta', sno: '7', nombre: 'Ana Ruiz', producto: 'Café 3 en 1' },
    { fila: 3, fecha: '2026-11-25', tipo: 'Venta', sno: '', nombre: 'don Jorge', producto: 'Ganocafé' },
    { fila: 4, fecha: '2026-12-15', tipo: 'Venta', sno: '', nombre: 'Don  Jorge', producto: 'Cocoa' },
    { fila: 5, fecha: '2026-11-28', tipo: 'Comisión', sno: '', nombre: '', producto: '' },
    { fila: 6, fecha: '2026-06-01', tipo: 'Venta', sno: '9', nombre: 'Vieja', producto: 'X' },
  ];
  const r = g.recomprasPendientes(ventas, '2026-12-20', 25, {});
  assert.deepEqual(r.map((x) => [x.nombre, x.dias, x.producto]), [['Ana Ruiz', 30, 'Café 3 en 1']]);
  // Posponer hasta el 25 la oculta; después vuelve. "Listo" la oculta hasta una venta nueva.
  assert.equal(g.recomprasPendientes(ventas, '2026-12-20', 25, { 's:7': { ultima: '2026-11-20', hasta: '2026-12-25' } }).length, 0);
  assert.equal(g.recomprasPendientes(ventas, '2026-12-26', 25, { 's:7': { ultima: '2026-11-20', hasta: '2026-12-25' } }).length, 1);
  assert.equal(g.recomprasPendientes(ventas, '2026-12-20', 25, { 's:7': { ultima: '2026-11-20', listo: true } }).length, 0);
  assert.equal(g.recomprasPendientes(ventas, '2026-12-20', 25, { 's:7': { ultima: '2026-10-01', listo: true } }).length, 1);
  assert.equal(g.rellenarMensaje('Hola {nombre}, ¿y {producto}? {otro}', { nombre: 'Ana', producto: 'el café' }),
    'Hola Ana, ¿y el café? {otro}');
});

test('objeciones', () => {
  const p = g.promptObjecion('no tengo plata, llámame al 300 123 4567', { nombre: 'Ana Ruiz', segmento: 'Mamá', estado: 'Interesado', notas: '' });
  assert.ok(!/300 123/.test(p));
  assert.ok(/curan/.test(p));
  assert.deepEqual(g.leerObjecion('```json\n{"respuestas":["Te entiendo **mucho**.","B","C","D"]}\n```'), ['Te entiendo mucho.', 'B', 'C']);
  assert.throws(() => g.leerObjecion('{"respuestas":[]}'), /no devolvió/);
  const guardadas = [
    { fila: 2, objecion: 'No tengo dinero', respuesta: 'R1', veces: 1 },
    { fila: 3, objecion: 'Eso es una pirámide', respuesta: 'R2', veces: 5 },
    { fila: 4, objecion: 'No tengo tiempo ni dinero ahora', respuesta: 'R3', veces: 2 },
  ];
  assert.deepEqual(g.objecionesParecidas(guardadas, 'uy no, ahorita no tengo dinero').map((x) => x.fila), [4, 2]);
  assert.deepEqual(g.objecionesParecidas(guardadas, '¿eso no es pirámides?').map((x) => x.fila), [3]);
  assert.deepEqual(g.objecionesParecidas(guardadas, 'no'), []);
});

test('nota dictada con cita', () => {
  const j = (o) => JSON.stringify(o);
  const n = g.leerNota(j({ resultado: 'contesto', estado: 'Interesado', nota: 'Quiere ver precios', proximaFecha: '',
    proximoPaso: '', cita: { fecha: '2026-12-29', hora: '7:00' } }), 'llamada', '2026-12-24');
  assert.equal(n.cita, '2026-12-29 07:00');
  assert.equal(n.estado, 'Agendado');
  const sin = g.leerNota(j({ resultado: 'no_contesto', cita: { fecha: '2026-12-29', hora: '19:00' } }), 'llamada', '2026-12-24');
  assert.equal(sin.cita, '');
  const mala = g.leerNota(j({ resultado: 'contesto', estado: 'Respondió', cita: { fecha: '2026-12-01', hora: '19:00' } }), 'llamada', '2026-12-24');
  assert.equal(mala.cita, '');
  assert.equal(mala.estado, 'Respondió');
  assert.ok(/"cita"/.test(g.promptNota({ nombre: 'Ana' }, 'quedamos el martes a las 7', 'llamada', '2026-12-24')));
});

test('seguimiento de la venta y pedir referidos', () => {
  const ventas = [
    { fila: 2, fecha: '2026-12-20', tipo: 'Venta', sno: '7', nombre: 'Ana', producto: 'Café' },
    { fila: 3, fecha: '2026-12-10', tipo: 'Venta', sno: '', nombre: 'Jorge', producto: 'Cocoa' },
    { fila: 4, fecha: '2026-12-16', tipo: 'Inscripción', sno: '9', nombre: 'Luis', producto: 'Kit' },
    { fila: 5, fecha: '2026-12-23', tipo: 'Venta', sno: '', nombre: 'Marta', producto: 'Té' },
  ];
  const post = g.clientesPorAvisar(ventas, '2026-12-24', 3, 10, ['Venta'], {});
  assert.deepEqual(post.map((x) => x.nombre), ['Ana']);
  assert.equal(post[0].clave, 's:7|2026-12-20');
  assert.deepEqual(g.clientesPorAvisar(ventas, '2026-12-24', 3, 10, ['Venta'], { 's:7|2026-12-20': true }), []);
  const ref = g.clientesPorAvisar(ventas, '2026-12-24', 7, 30, ['Venta', 'Inscripción'], {});
  assert.deepEqual(ref.map((x) => [x.nombre, x.dias]), [['Jorge', 14], ['Luis', 8]]);
  // Una venta nueva vuelve a aparecer aunque la anterior estuviera marcada.
  const otra = ventas.concat([{ fila: 6, fecha: '2026-12-21', tipo: 'Venta', sno: '7', nombre: 'Ana', producto: 'Café' }]);
  assert.equal(g.clientesPorAvisar(otra, '2026-12-24', 3, 10, ['Venta'], { 's:7|2026-12-20': true })[0].fecha, '2026-12-21');
});

test('ranking de referidos', () => {
  const r = g.rankingReferidos([
    { sno: '1', nombre: 'Ana' }, { sno: '2', nombre: 'B', referidoPor: '1', estado: 'Inscrito' },
    { sno: '3', nombre: 'C', referidoPor: '1', estado: 'Interesado' }, { sno: '4', nombre: 'D', referidoPor: '9', estado: '' },
  ]);
  assert.deepEqual(r.map((x) => [x.nombre, x.total, x.interesados, x.inscritos]), [['Ana', 2, 2, 1], ['SNo 9', 1, 0, 0]]);
});

test('testimonios sugeridos', () => {
  const t = [
    { id: 'T1', para: 'Mamá', beneficio: 'Más energía', texto: 'Ya no me canso en la tarde', veces: 0 },
    { id: 'T2', para: 'Deportista', beneficio: 'Recuperación', texto: 'Entreno mejor', veces: 5 },
    { id: 'T3', para: '', beneficio: 'Digestión', texto: 'Me cayó muy bien el café', veces: 2 },
  ];
  assert.equal(g.sugerirTestimonios(t, { segmento: 'Mamá', notas: '' })[0].id, 'T1');
  assert.equal(g.sugerirTestimonios(t, { segmento: 'Otro', notas: 'Le preocupa la digestión' })[0].id, 'T3');
  assert.deepEqual(g.sugerirTestimonios(t, { segmento: 'Nada', notas: '' }).map((x) => x.id), ['T2', 'T3', 'T1']);
});

test('inventario: encuentra el producto vendido', () => {
  const items = [{ producto: 'Café 3 en 1' }, { producto: 'Café' }, { producto: 'Cocoa' }];
  assert.equal(g.productoDeInventario(items, 'café 3 en 1').producto, 'Café 3 en 1');
  assert.equal(g.productoDeInventario(items, 'Café 3 en 1 x 2 cajas').producto, 'Café 3 en 1');
  assert.equal(g.productoDeInventario(items, 'COCOA').producto, 'Cocoa');
  assert.equal(g.productoDeInventario(items, 'Té'), null);
  assert.equal(g.productoDeInventario(items, ''), null);
});

test('embudo por segmento, ciudades y modo viaje', () => {
  const cs = [];
  for (let i = 0; i < 12; i++) cs.push({ segmento: 'Mamá', llamadas: 1, estado: i < 6 ? 'Respondió' : 'Pendiente', fechaContesto: i < 6 ? '2026-12-01' : '' });
  cs[0].estado = 'Inscrito'; cs[1].estado = 'Interesado';
  cs.push({ segmento: 'Deportista', llamadas: 1, estado: 'Inscrito' }, { segmento: '', llamadas: 0, estado: 'Pendiente' });
  cs.push({ segmento: 'Mamá', descartado: true, llamadas: 5, estado: 'Inscrito' });
  const e = g.embudoPorSegmento(cs);
  assert.equal(e[0].segmento, 'Mamá');
  assert.deepEqual([e[0].contactados, e[0].contestaron, e[0].interesados, e[0].inscritos, e[0].tasaInscrito], [12, 6, 2, 1, 8]);
  assert.equal(e[1].segmento, 'Deportista');
  assert.equal(e[1].pocosDatos, true);
  assert.equal(e.find((x) => x.segmento === 'Sin segmento').contactados, 0);

  const gente = [
    { nombre: 'A', ciudad: 'Cartago', estado: 'Pendiente', prioridad: 5 },
    { nombre: 'B', ciudad: 'cartago ', estado: 'Interesado', prioridad: 50 },
    { nombre: 'C', ciudad: 'Cartagena', estado: 'Agendado', prioridad: '' },
    { nombre: 'D', ciudad: 'Cartago', estado: 'No interesado' },
    { nombre: 'E', ciudad: 'Cartago', estado: 'Pendiente', prioridad: 1 },
    { nombre: 'F', ciudad: 'Pereira', estado: 'Pendiente', numeroEquivocado: true },
  ];
  assert.deepEqual(g.ciudadesDe(gente), [{ ciudad: 'Cartago', total: 4 }, { ciudad: 'Cartagena', total: 1 }, { ciudad: 'Pereira', total: 1 }]);
  assert.deepEqual(g.contactosDeViaje(gente, 'Cartago').map((c) => c.nombre), ['B', 'E', 'A']);
  assert.deepEqual(g.contactosDeViaje(gente, 'cartagena').map((c) => c.nombre), ['C']);
  assert.deepEqual(g.contactosDeViaje(gente, ''), []);
});

test('socios quietos y los que volvieron', () => {
  const socios = [
    { id: 'S1', nombre: 'Andrés', inicio: '2026-09-01' }, { id: 'S2', nombre: 'Pedro', inicio: '2026-12-01' },
    { id: 'S3', nombre: 'Luisa', inicio: '2026-08-01' }, { id: 'S4', nombre: 'Marta', inicio: '' },
  ];
  const prod = [{ socioId: 'S1', fecha: '2026-10-15' }, { socioId: 'S3', fecha: '2026-12-20' }];
  const seg = [{ socioId: 'S2', creado: '2026-12-10', actualizado: '2026-12-12' }];
  const r = g.sociosQuietos(socios, seg, prod, '2026-12-24', 30, { S3: '2026-12-10', S1: '2026-12-01' });
  assert.deepEqual(r.quietos.map((q) => [q.nombre, q.diasQuieto, q.escrito]), [['Andrés', 70, '2026-12-01']]);
  assert.deepEqual(r.volvieron.map((q) => q.nombre), ['Luisa']);
  const p = g.promptReactivar({ nombre: 'Andrés Gómez', rango: 'Plata' }, 70, 200);
  assert.ok(/70 días/.test(p) && /Andrés/.test(p) && !/Gómez/.test(p));
});

test('próximas acciones: hora y orden', () => {
  assert.equal(g.horaValida('7:05'), '07:05');
  assert.equal(g.horaValida('19:30'), '19:30');
  assert.equal(g.horaValida('25:00'), '');
  assert.equal(g.horaValida('mañana'), '');
  const a = [
    { id: 'A1', fecha: '2026-12-26', hora: '', texto: 'Enviar video', creada: '2026-12-20' },
    { id: 'A2', fecha: '2026-12-24', hora: '18:00', texto: 'Llamar', creada: '2026-12-20' },
    { id: 'A3', fecha: '2026-12-24', hora: '09:00', texto: 'Pedir producto', creada: '2026-12-21' },
    { id: 'A4', fecha: '2026-12-22', hora: '', texto: 'Atrasada', creada: '2026-12-19' },
    { id: 'A5', fecha: '2026-12-23', hora: '', texto: 'Hecha', hecha: true, creada: '2026-12-19' },
    { id: 'A6', fecha: '2026-12-24', hora: '', texto: 'Sin hora', creada: '2026-12-18' },
  ];
  assert.deepEqual(g.accionesPendientes(a, '2026-12-24').map((x) => x.id), ['A4', 'A3', 'A2', 'A6']);
  assert.deepEqual(g.accionesPendientes(a, '').map((x) => x.id), ['A4', 'A3', 'A2', 'A6', 'A1']);
});
