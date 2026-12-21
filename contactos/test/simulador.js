// Ejecuta apps-script/Codigo.gs contra una hoja de cálculo simulada en memoria.
const fs = require('fs');
const path = require('path');
const vm = require('vm');

function crearEntorno() {
  const hojas = {};
  const props = {};
  const estado = { visitante: 'yo@example.com', ahora: new Date('2026-12-21T14:00:00Z') };
  const hoja = () => {
    const d = [];
    const rango = (f, c, nf = 1, nc = 1) => {
      const r = {
        getValues: () => Array.from({ length: nf }, (_, i) =>
          Array.from({ length: nc }, (_, j) => (d[f - 1 + i] || [])[c - 1 + j] ?? '')),
        setValues: (v) => {
          v.forEach((fila, i) => {
            d[f - 1 + i] = d[f - 1 + i] || [];
            fila.forEach((x, j) => { d[f - 1 + i][c - 1 + j] = String(x).replace(/^'/, ''); });
          });
          return r;
        },
      };
      ['setNumberFormat', 'setFontWeight', 'setBackground', 'setFontColor'].forEach((m) => { r[m] = () => r; });
      return r;
    };
    return {
      datos: d, getRange: rango, getLastRow: () => d.length, getMaxRows: () => 1000,
      insertRowsAfter() {}, setFrozenRows() {}, appendRow: (v) => d.push(v.map(String)),
    };
  };
  const libro = {
    getSheetByName: (n) => hojas[n] || null,
    insertSheet: (n) => (hojas[n] = hoja()),
    getSpreadsheetTimeZone: () => 'America/Bogota',
  };
  let uuid = 0;
  const disparador = { timeBased: () => disparador, everyDays: () => disparador, atHour: () => disparador, create() {} };
  const ctx = {
    console,
    SpreadsheetApp: { getActive: () => libro, flush() {} },
    ScriptApp: { getProjectTriggers: () => [], newTrigger: () => disparador },
    LockService: { getScriptLock: () => ({ waitLock() {}, releaseLock() {} }) },
    PropertiesService: { getScriptProperties: () => ({ getProperty: (k) => props[k] || null }) },
    Session: {
      getActiveUser: () => ({ getEmail: () => estado.visitante }),
      getEffectiveUser: () => ({ getEmail: () => 'yo@example.com' }),
    },
    ContentService: {
      MimeType: { JSON: 'json' },
      createTextOutput: (texto) => { const r = { texto, setMimeType: () => r }; return r; },
    },
    Utilities: {
      getUuid: () => `id${String(++uuid).padStart(6, '0')}-x`,
      formatDate: (d, tz, f) => {
        const p = Object.fromEntries(new Intl.DateTimeFormat('en-CA', {
          timeZone: tz, year: 'numeric', month: '2-digit', day: '2-digit',
          hour: '2-digit', minute: '2-digit', hourCycle: 'h23',
        }).formatToParts(d).map((x) => [x.type, x.value]));
        return f === 'HH:mm' ? `${p.hour}:${p.minute}` : `${p.year}-${p.month}-${p.day}`;
      },
    },
    Date: class extends Date {
      constructor(...a) { super(...(a.length ? a : [estado.ahora.getTime()])); }
    },
  };
  vm.createContext(ctx);
  vm.runInContext(fs.readFileSync(path.join(__dirname, '../apps-script/Codigo.gs'), 'utf8'), ctx);
  return {
    ctx, hojas, props, estado,
    fecha: (f) => { estado.ahora = new Date(`${f}T14:00:00Z`); },
  };
}

module.exports = { crearEntorno };
