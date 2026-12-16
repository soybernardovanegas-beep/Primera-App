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
    if (!row && !p.test && p.date && ensureBlocks_(sh, p.date)) {
      // se creó la semana que faltaba: buscar otra vez
      const last2 = sh.getLastRow(), from2 = Math.max(1, last2 - SCAN_ROWS + 1);
      const vals2 = sh.getRange(from2, 1, last2 - from2 + 1, 1).getDisplayValues();
      for (let i = vals2.length - 1; i >= 0; i--) {
        if (norm_(vals2[i][0]) === want) { row = from2 + i; break; }
      }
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

/* ===== Crea automáticamente la semana (bloque) que falta ===== */
const BLOCK_COLS = 18; // A..R

function serial_(y, m, d) { return Math.round((Date.UTC(y, m - 1, d) - Date.UTC(1899, 11, 30)) / 86400000); }
function dowMon_(ser) { return (((ser - 2) % 7) + 7) % 7; } // 0 = lunes ... 6 = domingo

function ensureBlocks_(sh, dateStr) {
  const pr = String(dateStr).split('-').map(Number);
  if (pr.length !== 3 || pr.some(isNaN)) return false;
  const tgt = serial_(pr[0], pr[1], pr[2]);
  const tz = SpreadsheetApp.getActive().getSpreadsheetTimeZone();
  const A = sh.getRange(1, 1, sh.getMaxRows(), 1).getValues();
  const empty = function (r) { return String(A[r - 1] ? A[r - 1][0] : '').trim() === ''; };
  let lastA = 0;
  for (let i = A.length - 1; i >= 0; i--) { if (String(A[i][0]).trim() !== '') { lastA = i + 1; break; } }
  let ldr = 0, lser = 0;
  for (let r = lastA; r >= 1; r--) {
    const v = A[r - 1][0];
    if (v instanceof Date) {
      const q = Utilities.formatDate(v, tz, 'yyyy-MM-dd').split('-').map(Number);
      lser = serial_(q[0], q[1], q[2]); ldr = r; break;
    }
  }
  if (!ldr || tgt <= lser || tgt - lser > 21) return false; // solo semanas futuras cercanas
  let hdr = 0;
  for (let r = ldr; r >= 1; r--) { if (/^ciclo/i.test(String(A[r - 1][0]).trim())) { hdr = r; break; } }
  if (!hdr) return false;

  const weekEnd = lser + (6 - dowMon_(lser));
  const extra = tgt > weekEnd ? Math.ceil((tgt - weekEnd) / 7) : 0;
  const needRows = hdr + 9 + 10 * extra;
  if (needRows > sh.getMaxRows()) sh.insertRowsAfter(sh.getMaxRows(), needRows - sh.getMaxRows());

  // 1) completar los días hasta el domingo
  let r = ldr, s = lser;
  while (dowMon_(s) < 6) {
    if (!empty(r + 1)) return false;
    sh.getRange(r, 1, 1, BLOCK_COLS).copyTo(sh.getRange(r + 1, 1, 1, BLOCK_COLS));
    sh.getRange(r + 1, 2, 1, BLOCK_COLS - 1).clearContent();
    sh.getRange(r + 1, 1).setValue(s + 1);
    r++; s++;
  }
  // 2) fila "total" y "metas" si faltan
  if (empty(hdr + 8) && empty(hdr + 9)) {
    let tr = 0;
    for (let q = hdr - 1; q >= 1; q--) { if (/^total/i.test(String(A[q - 1][0]).trim())) { tr = q; break; } }
    if (tr) {
      sh.getRange(tr, 1, 2, BLOCK_COLS).copyTo(sh.getRange(hdr + 8, 1, 2, BLOCK_COLS));
      sh.getRange(hdr + 9, 2, 1, BLOCK_COLS - 1).clearContent();
    } else {
      sh.getRange(hdr + 8, 1).setValue('total ');
      ['B', 'C', 'D', 'E', 'F'].forEach(function (c) { sh.getRange(c + (hdr + 8)).setFormula('=SUM(' + c + (hdr + 1) + ':' + c + (hdr + 7) + ')'); });
      sh.getRange(hdr + 9, 1).setValue('metas proxima semana');
    }
  }
  // 3) bloques nuevos (copia del anterior, sin datos)
  let end = hdr + 9, endSer = s;
  while (endSer < tgt) {
    const nh = end + 1;
    sh.getRange(hdr, 1, 10, BLOCK_COLS).copyTo(sh.getRange(nh, 1, 10, BLOCK_COLS));
    sh.getRange(nh + 1, 2, 7, BLOCK_COLS - 1).clearContent();
    for (let k = 0; k < 7; k++) sh.getRange(nh + 1 + k, 1).setValue(endSer + 1 + k);
    sh.getRange(nh + 9, 2, 1, BLOCK_COLS - 1).clearContent();
    hdr = nh; end = nh + 9; endSer += 7;
  }
  SpreadsheetApp.flush();
  return true;
}

function out_(o) {
  return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON);
}
