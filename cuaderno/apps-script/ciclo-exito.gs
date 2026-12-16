/**
 * Cuaderno → Ciclo de Éxito (Google Sheets)
 * Pega este script en: tu hoja → Extensiones → Apps Script.
 * 1) Cambia TOKEN por una clave tuya (la misma que pondrás en la app).
 * 2) Implementar → Nueva implementación → Aplicación web
 *    · Ejecutar como: Yo   · Quién tiene acceso: Cualquier persona
 * 3) Copia la URL (termina en /exec) en Cuaderno → Ajustes → Cierre del día → Conexión.
 */
const TOKEN = 'CAMBIA-ESTA-CLAVE';
const DEFAULT_SHEET = 'números semanales';
const SCAN_ROWS = 90; // solo busca en las últimas filas (las etiquetas de día se repiten cada año)

function norm_(s) {
  return String(s || '').toLowerCase().replace(/\s+de\s+/g, ' ').replace(/\s+/g, ' ').trim();
}

function doGet(e) {
  const p = (e && e.parameter) || {};
  try {
    if (TOKEN === 'CAMBIA-ESTA-CLAVE' || p.token !== TOKEN) return out_({ ok: false, error: 'clave incorrecta' });
    const sh = SpreadsheetApp.getActive().getSheetByName(p.sheet || DEFAULT_SHEET);
    if (!sh) return out_({ ok: false, error: 'no existe la pestaña ' + (p.sheet || DEFAULT_SHEET) });
    const last = sh.getLastRow();
    const from = Math.max(1, last - SCAN_ROWS + 1);
    const vals = sh.getRange(from, 1, last - from + 1, 1).getDisplayValues();
    const want = norm_(p.label);
    let row = 0;
    for (let i = vals.length - 1; i >= 0; i--) {
      if (norm_(vals[i][0]) === want) { row = from + i; break; }
    }
    if (!row) return out_({ ok: false, error: 'no encontré la fila "' + p.label + '" en las últimas ' + SCAN_ROWS + ' filas' });
    if (p.test) return out_({ ok: true, row: row });
    const cols = JSON.parse(p.cols || '{"ll":"B","pl":"E","sg":"F","pr":"D"}');
    const NUM = ['ll', 'pl', 'sg', 'pr', 'ef', 'pe', 'ag', 'ru'];
    const TXT = ['ap', 'gr', 'me'];
    // Encabezados de la evaluación en el bloque de la semana (fila "ciclo N") si aún no están
    const HEAD = { ef: 'Esforzarme al máximo (1-5)', pe: 'Estar presente (1-5)', ag: 'Estar agradecido (1-5)', ru: 'Centrarme en mi rutina (1-5)', ap: '¿Qué aprendí hoy?', gr: '¿Qué agradezco hoy?', me: 'Meta más importante para mañana' };
    const above = sh.getRange(Math.max(1, row - 12), 1, Math.min(12, row - 1) + 1, 1).getDisplayValues();
    for (let i = above.length - 1; i >= 0; i--) {
      if (/^ciclo/i.test(String(above[i][0]).trim())) {
        const hr = Math.max(1, row - 12) + i;
        Object.keys(HEAD).forEach(function (k) {
          if (!cols[k]) return;
          const c = sh.getRange(cols[k] + hr);
          if (c.getDisplayValue() === '') c.setValue(HEAD[k]);
        });
        break;
      }
    }
    NUM.forEach(function (k) {
      if (p[k] === undefined || p[k] === '' || !cols[k]) return;
      const v = Number(p[k]);
      // las evaluaciones en 0 ("sin evaluar") dejan la celda vacía
      if (['ef', 'pe', 'ag', 'ru'].indexOf(k) >= 0 && v === 0) { sh.getRange(cols[k] + row).clearContent(); return; }
      sh.getRange(cols[k] + row).setValue(v);
    });
    TXT.forEach(function (k) {
      if (p[k] === undefined || !cols[k]) return;
      let v = String(p[k]);
      if (/^[=+\-@]/.test(v)) v = "'" + v; // evita que se interprete como fórmula
      sh.getRange(cols[k] + row).setValue(v);
    });
    return out_({ ok: true, row: row });
  } catch (err) {
    return out_({ ok: false, error: String(err) });
  }
}

function out_(o) {
  return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON);
}
