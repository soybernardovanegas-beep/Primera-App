// node contactos/test/prueba.js
const assert = require('assert');
const { crearEntorno } = require('./simulador');

const { ctx, hojas, fecha, props, estado } = crearEntorno();
ctx.instalar();
hojas.Config.datos.forEach((f) => {
  if (f[0] === 'Prospectos por día') f[1] = '3';
  if (f[0] === 'Prospectos por bloque') f[1] = '2';
});

const nombres = ['Ana', 'Beto', 'Carla', 'Dario', 'Elena'];
nombres.forEach((n, i) => ctx.apiAgregar({ nombre: n, telefono: `300111000${i}` }));
let d = ctx.apiDatos();
const id = (n) => d.contactos.find((c) => c.nombre === n).id;
const de = (n) => d.contactos.find((c) => c.nombre === n);
const pendientes = () => d.agenda.filter((a) => a.estado === 'Pendiente')
  .map((a) => d.contactos.find((c) => c.id === a.id).nombre);

assert.deepStrictEqual(pendientes(), ['Ana', 'Beto', 'Carla']);
assert.deepStrictEqual(d.agenda.map((a) => a.bloque), ['1', '1', '2']);
assert.strictEqual(d.enCola, 2);
assert.throws(() => ctx.apiAgregar({ nombre: 'Otra', telefono: '+57 300 111 0000' }), /ya está guardado/);

// Ana no contesta: hoy mismo queda escribirle, en su mismo bloque y sin gastar cupo.
d = ctx.apiRegistrar({ id: id('Ana'), resultado: 'no_contesto' });
assert.strictEqual(de('Ana').accion, 'Escribir WhatsApp');
assert.strictEqual(d.agenda.find((a) => a.id === id('Ana') && a.estado === 'Pendiente').bloque, '1');
d = ctx.apiRegistrar({ id: id('Ana'), resultado: 'escribi' });
assert.strictEqual(de('Ana').accion, 'Confirmar respuesta');
assert.strictEqual(de('Ana').fecha, '2026-12-22');
assert.strictEqual(de('Ana').llamadas, 1);
assert.strictEqual(de('Ana').whatsapps, 1);
assert.strictEqual(d.enCola, 2);
ctx.resumenNocturno();

// Día siguiente: Ana va primero; Beto y Carla, no llamados, pasan antes que los nuevos.
fecha('2026-12-22');
d = ctx.apiDatos();
assert.deepStrictEqual(pendientes(), ['Ana', 'Beto', 'Carla']);
assert.strictEqual(d.agenda.find((a) => a.id === id('Beto')).desde, '2026-12-21');
assert.strictEqual(hojas.Agenda.datos.filter((f) => f[7] === 'Pasó al siguiente día').length, 2);

// No respondió el WhatsApp: se llama el mismo día.
d = ctx.apiRegistrar({ id: id('Ana'), resultado: 'no_respondio' });
assert.strictEqual(de('Ana').accion, 'Llamar');
assert.strictEqual(de('Ana').fecha, '2026-12-22');
assert.strictEqual(de('Ana').whatsapps, 1);
assert.strictEqual(de('Ana').llamadas, 1);

// Cerrar un contacto y programar otro en una fecha elegida.
d = ctx.apiRegistrar({ id: id('Beto'), resultado: 'contesto_no' });
assert.strictEqual(de('Beto').estado, 'No interesado');
assert.strictEqual(de('Beto').accion, '');
d = ctx.apiRegistrar({ id: id('Carla'), resultado: 'contesto_despues', fecha: '2026-12-29', nota: '=1+1' });
assert.strictEqual(de('Carla').fecha, '2026-12-29');
assert.throws(() => ctx.apiRegistrar({ id: id('Ana'), resultado: 'contesto_despues', fecha: '2026-01-01' }), /anterior/);

// Tras el máximo de intentos queda en pausa.
for (let i = 0; i < 4; i++) d = ctx.apiRegistrar({ id: id('Ana'), resultado: 'no_contesto' });
assert.strictEqual(de('Ana').estado, 'En pausa');
assert.strictEqual(de('Ana').fecha, '2027-01-21');

// Contacto escrito a mano en la hoja.
hojas.Contactos.datos.push(['', 'Fabio', '+573009998877']);
d = ctx.apiDatos();
assert.ok(de('Fabio').id);
assert.strictEqual(de('Fabio').accion, 'Llamar');

// Registro diario sin clave de IA.
d = ctx.apiResumen();
assert.strictEqual(d.registro.length, 2);
assert.match(d.registro[0].resumen, /llamadas/);

// Anotación suelta: no cambia el siguiente paso ni cuenta como llamada.
const antes = de('Fabio');
d = ctx.apiAnotar({ id: id('Fabio'), nota: 'Buzón de voz' });
assert.match(de('Fabio').notas, /Buzón de voz/);
assert.strictEqual(de('Fabio').accion, antes.accion);
assert.strictEqual(de('Fabio').fecha, antes.fecha);
assert.strictEqual(de('Fabio').llamadas, 0);
assert.throws(() => ctx.apiAnotar({ id: id('Fabio'), nota: ' ' }), /anotación/);

// Fechas en que contestó, no contestó o no era el número.
assert.strictEqual(de('Ana').noContesto.length, 5);
assert.match(de('Ana').noContesto[0], /^2026-12-21 \d\d:\d\d$/);
assert.strictEqual(de('Carla').contesto.length, 1);
d = ctx.apiRegistrar({ id: id('Fabio'), resultado: 'errado' });
assert.match(de('Fabio').errado, /^2026-12-22/);
const fila = () => hojas.Contactos.datos.find((f) => f[1] === 'Ana');
assert.strictEqual(fila()[18], '5');
// Reinstalar completa las columnas a partir del historial.
fila()[18] = '';
ctx.instalar();
assert.strictEqual(fila()[18], '5');
assert.strictEqual(hojas.Contactos.datos[0][22], 'No es el número');

// Domingo: no se arman bloques.
fecha('2026-12-27');
d = ctx.apiDatos();
assert.strictEqual(d.laborable, false);
assert.strictEqual(d.agenda.length, 0);

// Publicada como "Cualquier persona": un extraño no ve nada.
estado.visitante = '';
assert.throws(() => ctx.apiDatos(), /Sin permiso/);
assert.throws(() => ctx.apiRegistrar({}), /Sin permiso/);
assert.match(ctx.doGet().texto, /Acceso privado/);
const pedir = (clave, funcion) => JSON.parse(ctx.doPost({ postData: { contents: JSON.stringify({ clave, funcion }) } }).texto);
assert.strictEqual(pedir('', 'apiDatos').error, 'Clave incorrecta');
props.CLAVE_APP = 'secreta';
assert.strictEqual(pedir('mala', 'apiDatos').error, 'Clave incorrecta');
assert.strictEqual(pedir('secreta', 'instalar').error, 'Operación desconocida');
assert.strictEqual(pedir('secreta', 'constructor').error, 'Operación desconocida');
assert.ok(pedir('secreta', 'apiDatos').ok.contactos.length);

console.log('Todas las pruebas pasaron');
