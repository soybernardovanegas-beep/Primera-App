/**
 * Mi Red Sheets — programa de la hoja (Google Apps Script).
 *
 * Conecta la app "Mi Red Sheets" con la hoja de contactos y la mantiene al
 * día sola:
 *   - Cada mañana arma el bloque de prospectos del día y pasa al día
 *     siguiente los que no se contactaron.
 *   - Registra cada llamada o WhatsApp: veces que no contestó y sus fechas,
 *     fecha en que contestó, número equivocado y el siguiente paso.
 *   - Cada noche escribe el registro del día con un resumen de Gemini.
 *
 * Instalación: ver mi_red/sheets_backend/INSTALAR.md en el repositorio.
 * Va en su propio archivo del proyecto (MiRedApp.gs): convive con otros
 * scripts de la hoja, como el onEdit que fecha la columna Acción.
 */

// ---------------------------------------------------------------------------
// Estructura de la hoja
// ---------------------------------------------------------------------------

var HOJA_CONTACTOS = 'Contactos calificados';
var HOJA_REGISTRO = 'Registro de contactos';
var HOJA_DIARIO = 'Registro diario IA';
var HOJA_CONFIG = 'App Mi Red';
var HOJA_MENSAJES = 'Mensajes';
var HOJA_EMBUDO = 'Embudo';
var HOJA_DESCARTADOS = 'Descartados';
var ENCABEZADO_DESCARTADOS = ['Fecha', 'SNo', 'Nombre', 'Teléfono', 'Segmento',
  'Ciudad', 'Calificación', 'Fila en Contactos calificados'];

// Columnas de "Contactos calificados" (1 = A). Las de la W en adelante las
// agrega configurarHoja(); las anteriores ya existían en la hoja.
var COL = {
  prioridad: 1, calificacion: 2, puntaje: 3, segmento: 4, nombre: 5,
  telefono: 6, otrosTelefonos: 7, pais: 8, ciudad: 9, email: 10,
  direccion: 11, senales: 12, siguienteAccion: 13, linkWa: 14, sno: 15,
  accion: 16, fechaAccion: 17, estado: 18, ultimoContacto: 19,
  proximoSeguimiento: 20, notas: 21, nivel: 22,
  bloque: 23, ultimoCanal: 24, llamadas: 25, whatsapps: 26, noContesto: 27,
  fechasSinRespuesta: 28, fechaContesto: 29, numeroEquivocado: 30,
  proximoPaso: 31, descartado: 32, cita: 33, cumple: 34, etiquetas: 35, secuencia: 36,
  referidoPor: 37
};
var TOTAL_COLUMNAS = 37;
// Encabezados de A a V (para una hoja nueva, creada desde la app).
var ENCABEZADO_BASE = ['Prioridad', 'Calificación', 'Puntaje', 'Segmento', 'Nombre',
  'Teléfono', 'Otros teléfonos', 'País', 'Ciudad', 'Email', 'Dirección',
  'Señales detectadas', 'Siguiente acción sugerida', 'Link WhatsApp', 'SNo', 'Acción',
  'Fecha calificación', 'Estado', 'Último contacto', 'Próximo seguimiento', 'Notas', 'Nivel'];
// Mensaje inicial por segmento para una hoja nueva.
var MENSAJE_OTRO = 'Hola {nombre}, ¿cómo estás? Hace rato no hablamos. Te quería contar ' +
  'de algo en lo que estoy trabajando y que creo que te puede interesar. ¿Tienes un momento?';
var SEGMENTO_IMPORTADO = 'Contactos del celular';
var NUEVAS_COLUMNAS = [
  'Bloque (fecha)', 'Último canal', 'Llamadas', 'WhatsApps',
  'No contestó (veces)', 'Fechas sin respuesta', 'Fecha contestó',
  'Número equivocado', 'Próximo paso', 'Descartado (no agregar)',
  'Cita (fecha y hora)', 'Cumpleaños (dd/mm)', 'Etiquetas', 'Vio la presentación',
  'Referido por (SNo)'
];
// Campos de fecha: se guardan como fecha de la hoja (dd/mm/aaaa).
var CAMPOS_FECHA = ['fechaAccion', 'ultimoContacto', 'proximoSeguimiento',
  'bloque', 'fechaContesto', 'secuencia'];

var ENCABEZADO_REGISTRO = ['Fecha', 'Hora', 'SNo', 'Nombre', 'Teléfono',
  'Canal', 'Resultado', 'Estado', 'Nota', 'Próximo paso', 'Próximo seguimiento'];
var ENCABEZADO_DIARIO = ['Fecha', 'Bloque asignado', 'Contactados del bloque',
  'Pasaron al día siguiente', 'Llamadas', 'WhatsApps', 'Contestaron',
  'No contestaron', 'Números equivocados', 'Interesados / agendados',
  'Resumen (Gemini)'];

// Estados que siguen en la fila de prospección (pueden entrar a un bloque).
var ESTADOS_POR_CONTACTAR = ['', 'Pendiente', 'No contesta'];
// Estados que se eligen cuando la persona contestó o respondió.
var ESTADOS_CONTESTO = ['Respondió', 'Interesado', 'Agendado',
  'No interesado', 'Inscrito'];
var ESTADO_EQUIVOCADO = 'Número equivocado';

// Reglas para los que no contestan.
var REGLA_WHATSAPP = 3;   // llamadas sin respuesta: sugerir WhatsApp
var REGLA_PAUSA = 5;      // intentos sin respuesta: pausa
var DIAS_PAUSA = 30;
var PASO_PAUSA = 'Pausa: no contesta (vuelve en ' + DIAS_PAUSA + ' días)';

// Mensajes de WhatsApp por situación (filas de la pestaña Mensajes que
// empiezan por "Situación: "). {nombre} = primer nombre, {cita} = la cita.
var PREFIJO_SITUACION = 'Situación: ';
var MENSAJES_SITUACION = [
  ['No contestó', 'Hola {nombre}, te llamé hace un rato y no pude comunicarme. ¿A qué hora te puedo llamar?'],
  ['¿Viste lo que te envié?', 'Hola {nombre}, ¿alcanzaste a ver lo que te envié? Quedo atento a tus dudas.'],
  ['Confirmar cita', 'Hola {nombre}, te escribo para confirmar nuestra cita del {cita}. ¿Seguimos en pie?'],
  ['Cumpleaños', '¡Feliz cumpleaños, {nombre}! 🎉 Que tengas un día muy especial. Un abrazo.'],
  ['Presentación día 1', 'Hola {nombre}, ¿qué te pareció la presentación? Cuéntame qué dudas te quedaron y te las resuelvo.'],
  ['Presentación día 3', 'Hola {nombre}, te comparto cómo le ha ido a personas que empezaron como tú. ¿Te gustaría que te cuente su historia?'],
  ['Presentación día 7', 'Hola {nombre}, ¿ya pensaste si arrancamos juntos? Si quieres, te acompaño hoy a hacer tu inscripción.'],
  ['Retomar', 'Hola {nombre}, ¿cómo vas? Hace unos días hablamos y no quería dejarte sin respuesta. ¿Sigues interesado? Tengo novedades para contarte.'],
  ['Segunda oportunidad', 'Hola {nombre}, ¡tiempo sin saludarte! Hace unos meses te conté de mi negocio y entendí que no era el momento. ¿Cómo has estado? Si en algún momento quieres saber las novedades, aquí estoy.'],
  ['Video', 'Hola {nombre}, te comparto el video de la presentación. Son pocos minutos y ahí se entiende todo: {enlace}']
];

// No interesados: se vuelven a mostrar después de estos días.
var DIAS_SEGUNDA_OPORTUNIDAD = 90;
// Etiqueta para que alguien no vuelva a salir en "Segunda oportunidad".
var ETIQUETA_NO_VOLVER = 'no volver';

// Enlaces de video con seguimiento (se abren por la aplicación web).
var HOJA_VIDEOS = 'Videos';
var ENCABEZADO_VIDEOS = ['Código', 'SNo', 'Nombre', 'Video', 'Enviado',
  'Primera vez que lo abrió', 'Veces', 'Última vez'];
var HOJA_TABLERO = 'Tablero';

// Interesados sin contacto hace estos días = "por rescatar".
var DIAS_RESCATE = 14;

// Plan de arranque de cada inscrito: [días desde la inscripción, paso].
var HOJA_ARRANQUE = 'Arranque';
var PASOS_ARRANQUE = [[0, 'Bienvenida'], [2, 'Primer pedido'], [7, 'Lista de 100'],
  [14, 'Primera presentación'], [30, 'Primera venta']];

// Temas que rotan para la idea de estado de WhatsApp.
var TEMAS_ESTADO = [
  'un tip sencillo de bienestar para el día',
  'el café como un momento para compartir con otros',
  'emprender desde casa y tener un ingreso extra',
  'una frase de motivación para emprendedores',
  'invitar a conversar a quien quiera conocer tu negocio',
  'hábitos de una persona organizada y constante',
  'agradecer a tus clientes y a tu equipo'
];

// Seguimiento después de la presentación: [días después, etiqueta, qué hacer].
var SECUENCIA = [
  [1, 'Presentación día 1', 'resolver dudas'],
  [3, 'Presentación día 3', 'compartir un testimonio'],
  [7, 'Presentación día 7', 'pedir la decisión']
];

// Ventas e ingresos.
var HOJA_VENTAS = 'Ventas';
var ENCABEZADO_VENTAS = ['Fecha', 'Tipo', 'SNo', 'Nombre', 'Producto', 'Valor', 'Notas'];
var TIPOS_VENTA = ['Venta', 'Inscripción', 'Comisión'];

// Catálogo de productos para compartir.
var HOJA_CATALOGO = 'Catálogo';
var ENCABEZADO_CATALOGO = ['Producto', 'Precio', 'Beneficios', 'Foto (enlace)', 'Activo (Sí/No)'];

// Copias de seguridad semanales en Google Drive.
var CARPETA_COPIAS = 'Copias de Mi Red';
var COPIAS_A_GUARDAR = 8;
// Mensajes de los eventos (filas "Evento: ..."). {evento}, {fecha}, {lugar}.
var PREFIJO_EVENTO = 'Evento: ';
var MENSAJES_EVENTO = [
  ['Invitación', 'Hola {nombre}, te invito a {evento} el {fecha}. {lugar} ¿Te reservo un cupo?'],
  ['Recordatorio', 'Hola {nombre}, te recuerdo que {evento} es el {fecha}. {lugar} ¡Te espero!'],
  ['Gracias por venir', 'Hola {nombre}, gracias por acompañarnos en {evento}. ¿Qué fue lo que más te gustó?']
];

// Eventos y presentaciones.
var HOJA_EVENTOS = 'Eventos';
var ENCABEZADO_EVENTOS = ['ID', 'Nombre', 'Fecha y hora', 'Lugar o enlace', 'Notas', 'Creado'];
var HOJA_INVITADOS = 'Invitados';
var ENCABEZADO_INVITADOS = ['Evento ID', 'Evento', 'SNo', 'Nombre', 'Teléfono', 'Estado', 'Actualizado'];
var ESTADOS_INVITADO = ['Invitado', 'Confirmó', 'Asistió', 'No asistió'];

// Limpieza de la hoja: registro de cada cambio.
var HOJA_LIMPIEZA = 'Limpieza';
var ENCABEZADO_LIMPIEZA = ['Fecha', 'SNo', 'Nombre', 'Cambio', 'Antes', 'Después'];

// Nivel de cada estado en el embudo (igual que la pestaña Embudo).
var NIVEL_ESTADO = {
  '': 0, 'Pendiente': 0, 'Contactado': 1, 'No contesta': 1, 'Respondió': 2,
  'No interesado': 2, 'Interesado': 3, 'Agendado': 4, 'Inscrito': 5,
  'Número equivocado': -1
};

var CONFIG_POR_DEFECTO = {
  'Tamaño del bloque diario': 25,
  'Modelo de Gemini': 'gemini-2.5-flash',
  'Hora del resumen diario (0-23)': 21,
  'Calificación automática (Sí/No)': 'Sí',
  'Meta de ingresos del mes': 0,
  'Siguiente rango': '',
  'Volumen para el siguiente rango': 0,
  'Resumen semanal por correo (Sí/No)': 'Sí',
  'Enlace del video de presentación': '',
  'Puntos personales para el siguiente rango': 0,
  'Puntos de grupo para el siguiente rango': 0,
  'Socios activos para el siguiente rango': 0,
  'Puntos para contar un socio activo': 0,
  'Días para recompra': 25,
  'Mensaje de recompra': 'Hola {nombre} 😊 ¿Cómo te ha ido con {producto}? Ya debe estar por terminarse, ¿te separo otro?',
  'Mensaje para confirmar cita': 'Hola {nombre} 😊 Te escribo para confirmar nuestra cita {cuando} a las {hora}. ¿Sigue en pie?',
  'Mensaje de seguimiento de venta': 'Hola {nombre} 😊 ¿Cómo te ha ido con {producto}? Cuéntame qué tal te pareció.',
  'Días para pedir referidos': 7,
  'Mensaje para pedir referidos': 'Hola {nombre} 😊 Me alegra mucho que estés disfrutando {producto}. ¿Conoces a 2 o 3 ' +
    'personas a las que también les pueda servir? Con gusto les cuento.',
  'Días para reactivar socios': 30
};
// Ajustes que la app puede cambiar.
var AJUSTES_DESDE_APP = ['Meta de ingresos del mes', 'Siguiente rango',
  'Volumen para el siguiente rango', 'Calificación automática (Sí/No)',
  'Resumen semanal por correo (Sí/No)', 'Enlace del video de presentación',
  'Puntos personales para el siguiente rango', 'Puntos de grupo para el siguiente rango',
  'Socios activos para el siguiente rango', 'Puntos para contar un socio activo', 'Días para recompra',
  'Días para pedir referidos', 'Días para reactivar socios'];

// ---------------------------------------------------------------------------
// Lógica pura (sin acceso a la hoja; se prueba con node en el repositorio)
// Las fechas son textos 'aaaa-mm-dd'.
// ---------------------------------------------------------------------------

function sumarDias(iso, dias) {
  var p = iso.split('-');
  var d = new Date(Date.UTC(+p[0], +p[1] - 1, +p[2] + dias));
  return d.toISOString().slice(0, 10);
}

function ddmm(iso) {
  var p = iso.split('-');
  return p[2] + '/' + p[1];
}

function estaPorContactar(estado) {
  return ESTADOS_POR_CONTACTAR.indexOf(String(estado || '').trim()) >= 0;
}

function tieneTelefono(c) {
  return String(c.telefono || '').replace(/\D/g, '').length >= 7;
}

function contactadoDesde(c, fecha) {
  return !!c.ultimoContacto && c.ultimoContacto >= fecha;
}

function esCandidato(c, hoy) {
  return !!c.nombre && tieneTelefono(c) && !c.numeroEquivocado && !c.descartado &&
    estaPorContactar(c.estado) && !c.bloque && !contactadoDesde(c, hoy) && !enPausa(c, hoy);
}

/** En pausa por no contestar: no entra a bloques hasta la fecha. */
function enPausa(c, hoy) {
  return /^Pausa/.test(c.proximoPaso || '') && !!c.proximoSeguimiento && c.proximoSeguimiento > hoy;
}

/** Consejo para la tarjeta según los intentos sin respuesta. */
function sugerenciaPara(c, hoy) {
  if (enPausa(c, hoy)) return 'En pausa: no contesta. Vuelve el ' + ddmm(c.proximoSeguimiento) + '.';
  var n = Number(c.noContesto) || 0;
  if (c.estado === 'No contesta' && n >= REGLA_WHATSAPP && (Number(c.whatsapps) || 0) === 0) {
    return n + ' llamadas sin respuesta: prueba por WhatsApp.';
  }
  return '';
}

/** Orden de los candidatos: marcados con Acción primero, luego prioridad. */
function compararCandidatos(a, b) {
  var am = a.accion ? 0 : 1;
  var bm = b.accion ? 0 : 1;
  if (am !== bm) return am - bm;
  var ap = typeof a.prioridad === 'number' ? a.prioridad : Infinity;
  var bp = typeof b.prioridad === 'number' ? b.prioridad : Infinity;
  if (ap !== bp) return ap - bp;
  return a.fila - b.fila;
}

/**
 * Arma el bloque de hoy. Los del bloque de un día anterior que no se
 * contactaron pasan a hoy; después se completa hasta `tamano` con
 * prospectos nuevos. Devuelve los cambios [{fila, bloque}].
 */
function asignarBloques(contactos, hoy, tamano) {
  var cambios = [];
  var enBloque = 0;
  contactos.forEach(function (c) {
    if (c.bloque && c.bloque < hoy && !contactadoDesde(c, c.bloque) &&
        estaPorContactar(c.estado) && !c.numeroEquivocado && !c.descartado) {
      cambios.push({ fila: c.fila, bloque: hoy });
      enBloque++;
    } else if (c.bloque === hoy) {
      enBloque++;
    }
  });
  var faltan = tamano - enBloque;
  if (faltan > 0) {
    contactos.filter(function (c) { return esCandidato(c, hoy); })
      .sort(compararCandidatos)
      .slice(0, faltan)
      .forEach(function (c) { cambios.push({ fila: c.fila, bloque: hoy }); });
  }
  return cambios;
}

// Quienes ya hacen parte del negocio (líderes, Diamantes, Platinos, socios,
// líneas directas de Gano Excel) no se califican como prospectos.
var SEGMENTOS_DEL_NEGOCIO = ['Líder / rango alto Gano', 'Socio / Red Gano Excel'];
var SENALES_DEL_NEGOCIO = /\b(rango|socio\/gano|linea directa)\b/;
var NOMBRES_DEL_NEGOCIO = /\b(diamantes?|platinos?|directos?|directas?|gano|ge|socios?|socias?)\b/;

function esDelNegocio(c, senales) {
  if (SEGMENTOS_DEL_NEGOCIO.indexOf(String(c.segmento || '').trim()) >= 0) return true;
  if (SENALES_DEL_NEGOCIO.test(normalizar(senales))) return true;
  return NOMBRES_DEL_NEGOCIO.test(normalizar(c.nombre));
}

/**
 * Sin Acción, con teléfono, todavía por contactar y que no sean del negocio,
 * por prioridad. senales(c) devuelve las señales detectadas (columna L).
 */
function porCalificar(contactos, senales) {
  var leer = senales || function () { return ''; };
  return contactos.filter(function (c) {
    return !c.accion && !!c.nombre && tieneTelefono(c) && !c.numeroEquivocado &&
      !c.descartado && estaPorContactar(c.estado) && !esDelNegocio(c, leer(c));
  }).sort(compararCandidatos);
}

/**
 * Califica un contacto: marca la Acción (Llamada o WhatsApp), llena la
 * Fecha calificación si está vacía y, si se pide, cambia la calificación
 * A-D y lo pone en el bloque de hoy.
 */
function calificar(c, d, hoy) {
  var accion = d.marca === 'WhatsApp' ? 'WhatsApp' : d.marca === 'Llamada' ? 'Llamada' : '';
  if (!accion) throw new Error('Elige Llamada o WhatsApp');
  var cambios = { accion: accion };
  if (!c.fechaAccion) cambios.fechaAccion = hoy;
  if (['A', 'B', 'C', 'D'].indexOf(d.calificacion) >= 0 && d.calificacion !== c.calificacion) {
    cambios.calificacion = d.calificacion;
  }
  if (d.alBloqueDeHoy && c.bloque !== hoy) cambios.bloque = hoy;
  return { cambios: cambios };
}

/** "No está interesado" desde la app, sin registrar una llamada. */
function marcarNoInteresado(c, hoy) {
  var linea = ddmm(hoy) + ' Marcado: No interesado';
  return {
    estado: 'No interesado',
    bloque: '',
    proximoSeguimiento: '',
    proximoPaso: '',
    notas: c.notas ? c.notas + '\n' + linea : linea
  };
}

/** Solo los campos que toca calificar, con valores válidos. */
function valoresParaDeshacer(antes) {
  var cambios = {};
  var a = antes || {};
  if ('accion' in a) cambios.accion = ['Llamada', 'WhatsApp'].indexOf(a.accion) >= 0 ? a.accion : '';
  if ('fechaAccion' in a) cambios.fechaAccion = /^\d{4}-\d{2}-\d{2}$/.test(a.fechaAccion) ? a.fechaAccion : '';
  if ('calificacion' in a) cambios.calificacion = ['A', 'B', 'C', 'D'].indexOf(a.calificacion) >= 0 ? a.calificacion : '';
  if ('bloque' in a) cambios.bloque = /^\d{4}-\d{2}-\d{2}$/.test(a.bloque) ? a.bloque : '';
  return cambios;
}

function etiquetaCanal(canal) {
  return canal === 'whatsapp' ? 'WhatsApp' : 'Llamada';
}

function etiquetaResultado(canal, resultado) {
  switch (resultado) {
    case 'no_contesto': return canal === 'whatsapp' ? 'No respondió' : 'No contestó';
    case 'contesto': return 'Contestó';
    case 'enviado': return 'Mensaje enviado';
    case 'respondio': return 'Respondió';
    case 'numero_equivocado': return 'Número equivocado';
  }
  throw new Error('Resultado desconocido: ' + resultado);
}

/** Siguiente paso por defecto según el estado en que queda la persona. */
function pasoPorEstado(estado, hoy) {
  switch (estado) {
    case 'Interesado': return { fecha: sumarDias(hoy, 2), paso: 'Enviar información y agendar' };
    case 'Agendado': return { fecha: sumarDias(hoy, 1), paso: 'Confirmar la cita' };
    case 'Inscrito': return { fecha: '', paso: 'Acompañar el arranque' };
    case 'No interesado': return { fecha: '', paso: '' };
    default: return { fecha: sumarDias(hoy, 3), paso: 'Hacer seguimiento' };
  }
}

/**
 * Aplica una llamada o un WhatsApp a un contacto.
 * accion = {canal: 'llamada'|'whatsapp', resultado, estado?, nota?,
 *           proximaFecha?, proximoPaso?}
 * Devuelve {cambios: {campo: valor}, registro: {...}}.
 */
function aplicarAccion(c, accion, hoy, hora) {
  var canal = accion.canal === 'whatsapp' ? 'whatsapp' : 'llamada';
  var resultado = accion.resultado;
  var manana = sumarDias(hoy, 1);
  var cambios = {
    accion: etiquetaCanal(canal),
    ultimoContacto: hoy,
    ultimoCanal: etiquetaCanal(canal)
  };
  // "Fecha calificación" (Q) es el día en que se marcó la Acción por primera
  // vez (así la usa el Histórico): solo se llena si está vacía, igual que el
  // onEdit del usuario.
  if (!c.fechaAccion) cambios.fechaAccion = hoy;
  if (canal === 'llamada') cambios.llamadas = (Number(c.llamadas) || 0) + 1;
  else cambios.whatsapps = (Number(c.whatsapps) || 0) + 1;

  var estado = c.estado || '';
  var proximaFecha = c.proximoSeguimiento || '';
  var proximoPaso = c.proximoPaso || '';

  if (resultado === 'no_contesto') {
    if (estaPorContactar(estado) || estado === 'Contactado') estado = 'No contesta';
    cambios.noContesto = (Number(c.noContesto) || 0) + 1;
    cambios.fechasSinRespuesta = (c.fechasSinRespuesta ? c.fechasSinRespuesta + ', ' : '') + ddmm(hoy);
    proximaFecha = manana;
    proximoPaso = canal === 'llamada' ? 'Volver a llamar o escribir por WhatsApp' : 'Llamar';
    if (cambios.noContesto >= REGLA_PAUSA) {
      proximaFecha = sumarDias(hoy, DIAS_PAUSA);
      proximoPaso = PASO_PAUSA;
    } else if (canal === 'llamada' && cambios.noContesto >= REGLA_WHATSAPP) {
      proximoPaso = 'Escribir por WhatsApp (' + cambios.noContesto + ' llamadas sin respuesta)';
    }
  } else if (resultado === 'enviado') {
    if (estaPorContactar(estado)) estado = 'Contactado';
    proximaFecha = manana;
    proximoPaso = 'Confirmar si respondió; si no, llamar';
  } else if (resultado === 'contesto' || resultado === 'respondio') {
    estado = ESTADOS_CONTESTO.indexOf(accion.estado) >= 0 ? accion.estado : 'Respondió';
    cambios.fechaContesto = hoy;
    var paso = pasoPorEstado(estado, hoy);
    proximaFecha = paso.fecha;
    proximoPaso = paso.paso;
  } else if (resultado === 'numero_equivocado') {
    estado = ESTADO_EQUIVOCADO;
    cambios.numeroEquivocado = 'Sí';
    proximaFecha = '';
    proximoPaso = 'Buscar el número correcto';
  } else {
    throw new Error('Resultado desconocido: ' + resultado);
  }

  if (accion.proximaFecha) proximaFecha = accion.proximaFecha;
  if (accion.proximoPaso) proximoPaso = accion.proximoPaso;
  cambios.estado = estado;
  cambios.proximoSeguimiento = proximaFecha;
  cambios.proximoPaso = proximoPaso;

  var nota = String(accion.nota || '').trim();
  var linea = ddmm(hoy) + ' ' + etiquetaCanal(canal) + ': ' +
    etiquetaResultado(canal, resultado) + (nota ? ' – ' + nota : '');
  cambios.notas = c.notas ? c.notas + '\n' + linea : linea;

  return {
    cambios: cambios,
    registro: {
      fecha: hoy, hora: hora || '', sno: c.sno, nombre: c.nombre,
      telefono: c.telefono, canal: etiquetaCanal(canal),
      resultado: etiquetaResultado(canal, resultado), estado: estado,
      nota: nota, proximoPaso: proximoPaso, proximaFecha: proximaFecha
    }
  };
}

/** Números del día a partir del registro y de los bloques. */
function estadisticasDelDia(registros, contactos, fecha) {
  var delDia = registros.filter(function (r) { return r.fecha === fecha; });
  var cuenta = function (f) { return delDia.filter(f).length; };
  var bloque = contactos.filter(function (c) { return c.bloque === fecha; });
  var contactadosBloque = bloque.filter(function (c) { return contactadoDesde(c, fecha); }).length;
  return {
    fecha: fecha,
    bloqueAsignado: bloque.length,
    contactadosBloque: contactadosBloque,
    pasanAlSiguiente: bloque.filter(function (c) {
      return !contactadoDesde(c, fecha) && estaPorContactar(c.estado) && !c.numeroEquivocado;
    }).length,
    llamadas: cuenta(function (r) { return r.canal === 'Llamada'; }),
    whatsapps: cuenta(function (r) { return r.canal === 'WhatsApp'; }),
    contestaron: cuenta(function (r) { return r.resultado === 'Contestó' || r.resultado === 'Respondió'; }),
    noContestaron: cuenta(function (r) { return r.resultado === 'No contestó' || r.resultado === 'No respondió'; }),
    equivocados: cuenta(function (r) { return r.resultado === 'Número equivocado'; }),
    interesados: cuenta(function (r) { return ['Interesado', 'Agendado', 'Inscrito'].indexOf(r.estado) >= 0; }),
    entradas: delDia
  };
}

function plural(n, uno, varios) { return n + ' ' + (n === 1 ? uno : varios); }

function resumenSinIA(s) {
  if (s.llamadas + s.whatsapps === 0) {
    return 'No se registraron contactos este día.' +
      (s.pasanAlSiguiente ? ' ' + plural(s.pasanAlSiguiente, 'prospecto pasó', 'prospectos pasaron') + ' al día siguiente.' : '');
  }
  return 'Hiciste ' + plural(s.llamadas, 'llamada', 'llamadas') + ' y enviaste ' + s.whatsapps +
    ' WhatsApp. Contestaron ' + s.contestaron + ', no contestaron ' +
    s.noContestaron + (s.equivocados ? ' y hubo ' + plural(s.equivocados, 'número equivocado', 'números equivocados') : '') +
    '. Interesados o agendados: ' + s.interesados + '. Del bloque contactaste ' +
    s.contactadosBloque + ' de ' + s.bloqueAsignado + '.';
}

function primerNombre(nombre) {
  var limpio = String(nombre || '').replace(/^(lid|pte|ge|socio|don|doña|sr|sra)\.?\s+/i, '');
  var palabra = (limpio.split(/\s+/)[0] || '').toLowerCase();
  return palabra.charAt(0).toUpperCase() + palabra.slice(1);
}

function textoSemana(w) {
  return 'Semana (' + w.desde + ' a ' + w.hasta + '): días con actividad ' + w.diasActivos +
    ', llamadas ' + w.llamadas + ', WhatsApp ' + w.whatsapps + ', contestaron ' +
    w.contestaron + ', interesados o agendados ' + w.interesados + '.';
}

/** Totales de los 7 días que terminan en fecha. */
function resumenSemana(registros, fecha) {
  var desde = sumarDias(fecha, -6);
  var r = registros.filter(function (x) { return x.fecha >= desde && x.fecha <= fecha; });
  var dias = {};
  r.forEach(function (x) { dias[x.fecha] = true; });
  return {
    desde: desde, hasta: fecha, diasActivos: Object.keys(dias).length,
    llamadas: r.filter(function (x) { return x.canal === 'Llamada'; }).length,
    whatsapps: r.filter(function (x) { return x.canal === 'WhatsApp'; }).length,
    contestaron: r.filter(esConversacion).length,
    interesados: r.filter(function (x) { return ['Interesado', 'Agendado', 'Inscrito'].indexOf(x.estado) >= 0; }).length
  };
}

function esConversacion(r) { return r.resultado === 'Contestó' || r.resultado === 'Respondió'; }

function promptResumen(s) {
  var detalle = s.entradas.slice(0, 120).map(function (r) {
    return '- ' + primerNombre(r.nombre) + ' | ' + r.canal + ' | ' + r.resultado +
      ' | estado: ' + r.estado + (r.nota ? ' | nota: ' + r.nota.slice(0, 160) : '');
  }).join('\n');
  return 'Eres el asistente de un emprendedor de network marketing en Colombia. ' +
    'Escribe en español un registro breve (máximo 120 palabras) de su jornada de ' +
    'prospección del ' + s.fecha + ', en segunda persona y con tono motivador pero ' +
    'concreto. Incluye: qué hizo, quiénes mostraron interés (solo primer nombre), ' +
    'cuántos quedaron pendientes y 2 recomendaciones para mañana.' +
    (s.semana ? ' Termina con 1 o 2 frases sobre cómo va la semana completa.' : '') +
    ' No inventes datos.\n\n' +
    'Números: llamadas ' + s.llamadas + ', WhatsApp ' + s.whatsapps + ', contestaron ' +
    s.contestaron + ', no contestaron ' + s.noContestaron + ', números equivocados ' +
    s.equivocados + ', interesados o agendados ' + s.interesados + ', bloque asignado ' +
    s.bloqueAsignado + ', contactados del bloque ' + s.contactadosBloque +
    ', pasan al día siguiente ' + s.pasanAlSiguiente + '.\n' +
    (s.semana ? textoSemana(s.semana) + '\n' : '') + '\nContactos del día:\n' +
    (detalle || '(ninguno)');
}

// --- Horario, embudo y avance -------------------------------------------

/** Llamadas y contestadas por hora; la mejor franja de 2 horas. */
function horario(registros) {
  var porHora = [];
  for (var h = 0; h < 24; h++) porHora.push({ hora: h, llamadas: 0, contestaron: 0 });
  registros.forEach(function (r) {
    if (r.canal !== 'Llamada') return;
    var h = parseInt(String(r.hora).split(':')[0], 10);
    if (!(h >= 0 && h < 24)) return;
    porHora[h].llamadas++;
    if (r.resultado === 'Contestó') porHora[h].contestaron++;
  });
  var mejor = null;
  for (var i = 0; i < 23; i++) {
    var llamadas = porHora[i].llamadas + porHora[i + 1].llamadas;
    var contestaron = porHora[i].contestaron + porHora[i + 1].contestaron;
    if (llamadas < 5) continue;
    var tasa = contestaron / llamadas;
    if (!mejor || tasa > mejor.tasa) {
      mejor = { desde: i, hasta: i + 2, tasa: tasa, llamadas: llamadas, contestaron: contestaron };
    }
  }
  return { porHora: porHora, mejor: mejor };
}

/** Horas (0-23) en que cada SNo contestó una llamada. */
function horasQueContesta(registros) {
  var mapa = {};
  registros.forEach(function (r) {
    if (r.canal !== 'Llamada' || r.resultado !== 'Contestó') return;
    var h = parseInt(String(r.hora).split(':')[0], 10);
    if (!(h >= 0 && h < 24)) return;
    (mapa[r.sno] = mapa[r.sno] || []).push(h);
  });
  return mapa;
}

function contestaCerca(horas, ahora) {
  return (horas || []).some(function (h) { return Math.abs(h - ahora) <= 1; });
}

/** Embudo acumulado por nivel, como la pestaña Embudo. */
function embudo(contactos) {
  var etapas = [
    { etapa: 'Contactados', nivel: 1 }, { etapa: 'Respondieron', nivel: 2 },
    { etapa: 'Interesados', nivel: 3 }, { etapa: 'Agendados', nivel: 4 },
    { etapa: 'Inscritos', nivel: 5 }
  ];
  var pendientes = 0;
  var niveles = contactos.map(function (c) {
    var n = NIVEL_ESTADO[c.estado] !== undefined ? NIVEL_ESTADO[c.estado] : 0;
    if (n === 0 && c.accion) pendientes++;
    return n;
  });
  return {
    pendientes: pendientes,
    etapas: etapas.map(function (e) {
      return { etapa: e.etapa, contactos: niveles.filter(function (n) { return n >= e.nivel; }).length };
    })
  };
}

/** De cada 100 llamadas / WhatsApp, cuántos contestan y se interesan. */
function conversion(registros) {
  var interes = function (r) { return ['Interesado', 'Agendado', 'Inscrito'].indexOf(r.estado) >= 0; };
  var llamadas = registros.filter(function (r) { return r.canal === 'Llamada'; });
  var whatsapps = registros.filter(function (r) { return r.canal === 'WhatsApp'; });
  return {
    llamadas: llamadas.length,
    contestaron: llamadas.filter(function (r) { return r.resultado === 'Contestó'; }).length,
    interesadosLlamada: llamadas.filter(interes).length,
    whatsapps: whatsapps.length,
    respondieron: whatsapps.filter(function (r) { return r.resultado === 'Respondió'; }).length,
    interesadosWhatsapp: whatsapps.filter(interes).length
  };
}

/** Contactos y conversaciones de cada uno de los últimos dias (de hoy hacia atrás). */
function porDia(registros, hoy, dias) {
  var mapa = {};
  registros.forEach(function (r) {
    var d = mapa[r.fecha] = mapa[r.fecha] || { contactos: 0, conversaciones: 0 };
    d.contactos++;
    if (esConversacion(r)) d.conversaciones++;
  });
  var lista = [];
  for (var i = 0; i < dias; i++) {
    var f = sumarDias(hoy, -i);
    var d = mapa[f] || { contactos: 0, conversaciones: 0 };
    lista.push({ fecha: f, contactos: d.contactos, conversaciones: d.conversaciones });
  }
  return lista;
}

// --- Citas ----------------------------------------------------------------

function validarCita(fecha, hora) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(String(fecha || ''))) throw new Error('Fecha de la cita no válida');
  if (!/^([01]\d|2[0-3]):[0-5]\d$/.test(String(hora || ''))) throw new Error('Hora de la cita no válida');
  return fecha + ' ' + hora;
}

/** Cambios de la hoja al agendar una cita. */
function agendar(c, fecha, hora, hoy) {
  var cita = validarCita(fecha, hora);
  var linea = ddmm(hoy) + ' Cita agendada: ' + ddmm(fecha) + ' ' + hora;
  return {
    cita: cita, estado: 'Agendado', proximoSeguimiento: fecha,
    proximoPaso: 'Cita ' + ddmm(fecha) + ' ' + hora,
    notas: c.notas ? c.notas + '\n' + linea : linea
  };
}

function etiquetaCita(cita) {
  var p = String(cita || '').split(' ');
  return p.length === 2 ? ddmm(p[0]) + ' a las ' + p[1] : '';
}

// --- Gemini para calificar --------------------------------------------------

function sinTelefonos(texto) {
  return String(texto || '').replace(/\+?\d[\d\s().-]{6,}\d/g, '[número]');
}

function promptCalificar(c, senales, sugerido) {
  return 'Eres el asistente de un emprendedor de network marketing (Gano Excel, productos ' +
    'de bienestar) en Colombia. Califica a este prospecto para decidir a quién contactar ' +
    'primero. A = muy probable que se interese, B = probable, C = poco probable, D = casi nada.\n' +
    'Responde SOLO un JSON con: "calificacion" (A, B, C o D), "canal" ("Llamada" o ' +
    '"WhatsApp"), "mensaje" (un WhatsApp corto y cálido en español de Colombia para ' +
    'iniciar la conversación, usando el primer nombre, sin prometer ingresos) y "razon" ' +
    '(una frase).\n\n' +
    'Primer nombre: ' + primerNombre(c.nombre) + '\n' +
    'Segmento: ' + (c.segmento || '—') + '\n' +
    'Ciudad: ' + (c.ciudad || '—') + '\n' +
    'Calificación actual: ' + (c.calificacion || '—') + '\n' +
    'Señales detectadas: ' + (sinTelefonos(senales) || '—') + '\n' +
    'Siguiente acción sugerida en la hoja: ' + (sinTelefonos(sugerido) || '—') + '\n' +
    'Notas: ' + (sinTelefonos(c.notas).slice(-800) || '—');
}

function leerSugerencia(texto) {
  var limpio = String(texto || '').replace(/^```(json)?/i, '').replace(/```\s*$/, '').trim();
  var j;
  try { j = JSON.parse(limpio); } catch (e) { throw new Error('Gemini no devolvió una sugerencia válida'); }
  var cal = String(j.calificacion || '').trim().toUpperCase();
  return {
    calificacion: ['A', 'B', 'C', 'D'].indexOf(cal) >= 0 ? cal : '',
    canal: /whats/i.test(j.canal) ? 'WhatsApp' : 'Llamada',
    mensaje: String(j.mensaje || '').trim(),
    razon: String(j.razon || '').trim()
  };
}

// --- Nota por voz con Gemini ------------------------------------------------

var DIAS_SEMANA = ['lunes', 'martes', 'miércoles', 'jueves', 'viernes', 'sábado', 'domingo'];

/** Día de la semana (0 = lunes) de una fecha 'aaaa-mm-dd'. */
function diaSemana(iso) {
  var p = iso.split('-');
  return (new Date(Date.UTC(+p[0], +p[1] - 1, +p[2])).getUTCDay() + 6) % 7;
}

function resultadosPorCanal(canal) {
  return canal === 'whatsapp'
    ? ['enviado', 'respondio', 'no_contesto', 'numero_equivocado']
    : ['contesto', 'no_contesto', 'numero_equivocado'];
}

function promptNota(c, texto, canal, hoy) {
  return 'Eres el asistente de un emprendedor de network marketing en Colombia. Acaba de ' +
    (canal === 'whatsapp' ? 'escribirle por WhatsApp' : 'llamar') + ' a un prospecto y dictó ' +
    'lo que pasó. Hoy es ' + DIAS_SEMANA[diaSemana(hoy)] + ' ' + hoy + '.\n' +
    'Responde SOLO un JSON con:\n' +
    '"resultado": uno de ' + JSON.stringify(resultadosPorCanal(canal)) + ',\n' +
    '"estado": si contestó o respondió, uno de ' + JSON.stringify(ESTADOS_CONTESTO) + '; si no, "",\n' +
    '"nota": la nota en español, breve y clara (máximo 2 frases), sin teléfonos,\n' +
    '"proximaFecha": la fecha del próximo seguimiento "aaaa-mm-dd" si la mencionó (calcula ' +
    '"el viernes", "mañana", "en 15 días" a partir de hoy); si no, "",\n' +
    '"proximoPaso": qué hacer en el próximo contacto (corto); si no se sabe, "",\n' +
    '"cita": si quedaron en verse o en una presentación con día y hora, {"fecha":"aaaa-mm-dd","hora":"HH:mm"} ' +
    '(24 horas; "a las 7 de la noche" = "19:00"); si no hay día y hora, null.\n' +
    'No inventes nada que no esté en lo dictado.\n\n' +
    'Prospecto: ' + primerNombre(c.nombre) + ' (estado actual: ' + (c.estado || 'Pendiente') + ')\n' +
    'Lo dictado: ' + sinTelefonos(texto).slice(0, 2000);
}

/** Valida lo que devolvió Gemini para la nota (lo inválido se descarta). */
function leerNota(texto, canal, hoy) {
  var limpio = String(texto || '').replace(/^```(json)?/i, '').replace(/```\s*$/, '').trim();
  var j;
  try { j = JSON.parse(limpio); } catch (e) { throw new Error('Gemini no devolvió una nota válida'); }
  var resultado = resultadosPorCanal(canal).indexOf(j.resultado) >= 0 ? j.resultado : '';
  var contesto = resultado === 'contesto' || resultado === 'respondio';
  var fecha = String(j.proximaFecha || '').trim();
  if (!/^\d{4}-\d{2}-\d{2}$/.test(fecha) || fecha < hoy || fecha > sumarDias(hoy, 366)) fecha = '';
  var cita = '';
  if (contesto && j.cita && typeof j.cita === 'object') {
    var cf = String(j.cita.fecha || '').trim();
    var ch = String(j.cita.hora || '').trim().replace(/^(\d):/, '0$1:');
    if (/^\d{4}-\d{2}-\d{2}$/.test(cf) && cf >= hoy && cf <= sumarDias(hoy, 120) &&
        /^([01]\d|2[0-3]):[0-5]\d$/.test(ch)) cita = cf + ' ' + ch;
  }
  var estado = contesto && ESTADOS_CONTESTO.indexOf(j.estado) >= 0 ? j.estado : '';
  if (cita) estado = 'Agendado';
  return {
    cita: cita,
    resultado: resultado,
    estado: estado,
    nota: sinTelefonos(String(j.nota || '').trim()).slice(0, 500),
    proximaFecha: fecha,
    proximoPaso: String(j.proximoPaso || '').trim().slice(0, 150)
  };
}

/** Fecha de una acción hecha sin conexión: solo de los últimos 7 días. */
function fechaOriginal(fecha, hoy) {
  var f = String(fecha || '');
  return /^\d{4}-\d{2}-\d{2}$/.test(f) && f <= hoy && f >= sumarDias(hoy, -7) ? f : hoy;
}

// --- Eventos ----------------------------------------------------------------

/** Cambios del contacto al marcar su estado en un evento. */
function cambiosPorInvitado(c, evento, estado, hoy) {
  if (ESTADOS_INVITADO.indexOf(estado) < 0) throw new Error('Estado no válido: ' + estado);
  var dia = String(evento.fecha || '').slice(0, 10);
  var linea = ddmm(hoy) + ' Evento "' + evento.nombre + '": ' + estado;
  var cambios = { notas: c.notas ? c.notas + '\n' + linea : linea };
  if (estado === 'Asistió') {
    var s = iniciarSecuencia({ notas: cambios.notas, estado: c.estado },
      /^\d{4}-\d{2}-\d{2}$/.test(dia) ? dia : hoy, hoy, 'Asistió a "' + evento.nombre + '"');
    Object.keys(s).forEach(function (k) { cambios[k] = s[k]; });
  }
  return cambios;
}

/** Cuántos invitados hay en cada estado. */
function contarInvitados(invitados) {
  var cuenta = { total: invitados.length };
  ESTADOS_INVITADO.forEach(function (e) { cuenta[e] = 0; });
  invitados.forEach(function (i) { if (cuenta[i.estado] !== undefined) cuenta[i.estado]++; });
  return cuenta;
}

// --- Limpieza de la hoja ------------------------------------------------------

function ultimosDiez(telefono) { return String(telefono || '').replace(/\D/g, '').slice(-10); }

/**
 * Problemas de la base: teléfonos repetidos, números incompletos, números
 * sin el formato +57 y contactos sin nombre. Los descartados no se revisan.
 * ignorados = {clave: true} que el usuario marcó como "está bien".
 */
function problemasDeLimpieza(contactos, ignorados) {
  var ign = ignorados || {};
  var porNumero = {};
  var incompletos = [];
  var sinFormato = [];
  var sinNombre = [];
  contactos.forEach(function (c) {
    if (c.descartado) return;
    var d = String(c.telefono || '').replace(/\D/g, '');
    if (!c.nombre && d.length) sinNombre.push(c);
    if (!d.length) return;
    if (d.length < 10 || d.length > 13) {
      if (!ign['i:' + c.sno]) incompletos.push(c);
      return;
    }
    (porNumero[d.slice(-10)] = porNumero[d.slice(-10)] || []).push(c);
    // Sin la clave +57 (10 dígitos de celular); el espaciado no importa.
    if (d.length === 10 && d.charAt(0) === '3') sinFormato.push(c);
  });
  var duplicados = Object.keys(porNumero).filter(function (k) {
    return porNumero[k].length > 1 && !ign['d:' + k];
  }).map(function (k) { return { clave: k, contactos: porNumero[k] }; });
  return { duplicados: duplicados, incompletos: incompletos, sinFormato: sinFormato, sinNombre: sinNombre };
}

/** Cambios para el contacto que se queda al unir duplicados. */
function unirContactos(queda, quitados) {
  var notas = [queda.notas].concat(quitados.map(function (q) {
    return q.notas ? '[Unido de ' + q.nombre + ' (SNo ' + q.sno + ')]\n' + q.notas : '';
  })).filter(function (x) { return x; }).join('\n');
  var todos = [queda].concat(quitados);
  var maxFecha = function (k) {
    return todos.map(function (x) { return x[k] || ''; }).sort().pop() || '';
  };
  var suma = function (k) {
    return todos.reduce(function (s, x) { return s + (Number(x[k]) || 0); }, 0);
  };
  var cambios = {
    notas: notas, llamadas: suma('llamadas'), whatsapps: suma('whatsapps'),
    noContesto: suma('noContesto'), ultimoContacto: maxFecha('ultimoContacto')
  };
  if (!queda.ciudad) {
    var ciudad = quitados.map(function (q) { return q.ciudad; }).filter(function (x) { return x; })[0];
    if (ciudad) cambios.ciudad = ciudad;
  }
  return cambios;
}

// --- Cumpleaños -----------------------------------------------------------------

/** 'dd/mm' válido o ''. Acepta "5/3", "05-03" o una fecha de la hoja. */
function normalizarCumple(valor) {
  var m = String(valor || '').trim().match(/^(\d{1,2})[\/\-.](\d{1,2})/);
  if (!m) return '';
  var d = +m[1], mes = +m[2];
  var maxDia = [31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31][mes - 1];
  if (!maxDia || d < 1 || d > maxDia) return '';
  return ('0' + d).slice(-2) + '/' + ('0' + mes).slice(-2);
}

/** Cumpleaños de hoy y de los próximos días: [{c, dias}]. */
function proximosCumples(contactos, hoy, dias) {
  var porFecha = {};
  for (var i = 0; i <= dias; i++) porFecha[ddmm(sumarDias(hoy, i))] = i;
  return contactos.filter(function (c) {
    return c.cumple && porFecha[c.cumple] !== undefined && !c.descartado;
  }).map(function (c) { return { c: c, dias: porFecha[c.cumple] }; })
    .sort(function (a, b) { return a.dias - b.dias || (a.c.nombre < b.c.nombre ? -1 : 1); });
}

// --- Etiquetas ------------------------------------------------------------------

function etiquetasDe(c) {
  return String(c.etiquetas || '').split(',').map(function (t) { return t.trim(); })
    .filter(function (t) { return t; });
}

/** Sin repetidas (sin importar tildes o mayúsculas), máximo 10 de 30 letras. */
function normalizarEtiquetas(lista) {
  var vistas = {};
  var salida = [];
  (lista || []).forEach(function (t) {
    var limpia = String(t || '').replace(/[,#]/g, ' ').replace(/\s+/g, ' ').trim().slice(0, 30);
    var k = normalizar(limpia);
    if (!limpia || vistas[k] || salida.length >= 10) return;
    vistas[k] = true;
    salida.push(limpia);
  });
  return salida.join(', ');
}

/** Etiquetas usadas y cuántos contactos tiene cada una. */
function contarEtiquetas(contactos) {
  var cuenta = {};
  var nombre = {};
  contactos.forEach(function (c) {
    etiquetasDe(c).forEach(function (t) {
      var k = normalizar(t);
      cuenta[k] = (cuenta[k] || 0) + 1;
      nombre[k] = nombre[k] || t;
    });
  });
  return Object.keys(cuenta).map(function (k) { return { etiqueta: nombre[k], contactos: cuenta[k] }; })
    .sort(function (a, b) { return b.contactos - a.contactos || (a.etiqueta < b.etiqueta ? -1 : 1); });
}

// --- Secuencia después de la presentación ------------------------------------------

/**
 * Siguiente paso de la secuencia: el primero con fecha > hoy (o >= hoy si
 * incluyeHoy). null si ya terminó.
 */
function siguientePasoSecuencia(inicio, hoy, incluyeHoy) {
  for (var i = 0; i < SECUENCIA.length; i++) {
    var fecha = sumarDias(inicio, SECUENCIA[i][0]);
    if (fecha > hoy || (incluyeHoy && fecha === hoy)) {
      return { n: i + 1, fecha: fecha, paso: SECUENCIA[i][1] + ': ' + SECUENCIA[i][2] };
    }
  }
  return null;
}

/** Empieza la secuencia (vio la presentación el día inicio). */
function iniciarSecuencia(c, inicio, hoy, motivo) {
  var desde = /^\d{4}-\d{2}-\d{2}$/.test(inicio || '') && inicio >= sumarDias(hoy, -1) ? inicio : hoy;
  var paso = siguientePasoSecuencia(desde, hoy, true);
  var linea = ddmm(hoy) + ' ' + (motivo || 'Vio la presentación') + ': empieza el seguimiento (días 1, 3 y 7)';
  var cambios = {
    secuencia: desde, proximoSeguimiento: paso.fecha, proximoPaso: paso.paso,
    notas: c.notas ? c.notas + '\n' + linea : linea
  };
  if (NIVEL_ESTADO[c.estado] === undefined || NIVEL_ESTADO[c.estado] < 3) cambios.estado = 'Interesado';
  return cambios;
}

/**
 * Después de registrar un contacto con secuencia activa: pasa al siguiente
 * paso (si no contestó, se queda en el mismo). Cambia `cambios`.
 */
function avanzarSecuencia(c, cambios, resultado, hoy, manual) {
  if (!c.secuencia || manual || resultado === 'no_contesto') return;
  if (['Inscrito', 'No interesado', ESTADO_EQUIVOCADO].indexOf(cambios.estado) >= 0) {
    cambios.secuencia = '';
    return;
  }
  var paso = siguientePasoSecuencia(c.secuencia, hoy, false);
  if (!paso) {
    cambios.secuencia = '';
    return;
  }
  cambios.proximoSeguimiento = paso.fecha;
  cambios.proximoPaso = paso.paso;
}

// --- Calificación automática -------------------------------------------------------

/** Nueva calificación según lo que pasó, o '' si no cambia. */
function calificacionAuto(c, estado, noContesto, resultado) {
  var orden = 'ABCD';
  var actual = String(c.calificacion || '').trim();
  var i = actual.length === 1 ? orden.indexOf(actual) : -1;
  var nueva = '';
  if (resultado === 'contesto' || resultado === 'respondio') {
    if (['Interesado', 'Agendado', 'Inscrito'].indexOf(estado) >= 0) nueva = 'A';
    else if (estado === 'No interesado') nueva = 'D';
    else if (estado === 'Respondió' && (i < 0 || i > 1)) nueva = 'B';
  } else if (resultado === 'no_contesto' && i >= 0 && i < 3 &&
      (noContesto === REGLA_WHATSAPP || noContesto === REGLA_PAUSA)) {
    nueva = orden.charAt(i + 1);
  }
  return nueva && nueva !== actual ? nueva : '';
}

// --- Resumen de una persona ---------------------------------------------------------

function promptPersona(c, historial, senales) {
  var lineas = historial.slice(-15).map(function (r) {
    return '- ' + r.fecha + ' ' + r.canal + ': ' + r.resultado + ' (estado ' + r.estado + ')' +
      (r.nota ? ' – ' + r.nota.slice(0, 200) : '');
  }).join('\n');
  return 'Eres el asistente de un emprendedor de network marketing (Gano Excel) en Colombia. ' +
    'Resume a este contacto en exactamente 3 líneas cortas en español, sin títulos ni viñetas ' +
    'de markdown:\n1) Quién es (segmento, ciudad, cómo va la relación).\n2) Qué le interesa y ' +
    'qué se ha hablado.\n3) Qué conviene hacer ahora y cómo (llamada o WhatsApp, con qué tema).\n' +
    'No inventes datos; si falta información, dilo.\n\n' +
    'Primer nombre: ' + primerNombre(c.nombre) + '\nSegmento: ' + (c.segmento || '—') +
    '\nCiudad: ' + (c.ciudad || '—') + '\nEstado: ' + (c.estado || 'Pendiente') +
    '\nCalificación: ' + (c.calificacion || '—') + '\nEtiquetas: ' + (c.etiquetas || '—') +
    '\nPróximo paso anotado: ' + (c.proximoPaso || '—') +
    '\nSeñales: ' + (sinTelefonos(senales) || '—') +
    '\nNotas: ' + (sinTelefonos(c.notas).slice(-1500) || '—') +
    '\nHistorial:\n' + (sinTelefonos(lineas) || '(sin registros)');
}

// --- Ventas -------------------------------------------------------------------------

function valorNumero(v) {
  if (typeof v === 'number') return v;
  var n = Number(String(v || '').replace(/[^\d,.-]/g, '').replace(/\./g, '').replace(',', '.'));
  return isFinite(n) ? n : 0;
}

/** Totales del mes 'aaaa-mm'. */
function resumenVentas(ventas, mes) {
  var delMes = ventas.filter(function (v) { return v.fecha.slice(0, 7) === mes; });
  var suma = function (tipo) {
    return delMes.filter(function (v) { return v.tipo === tipo; })
      .reduce(function (s, v) { return s + v.valor; }, 0);
  };
  var r = {
    mes: mes, ventas: suma('Venta'), comisiones: suma('Comisión'),
    inscripciones: delMes.filter(function (v) { return v.tipo === 'Inscripción'; }).length,
    numeroVentas: delMes.filter(function (v) { return v.tipo === 'Venta'; }).length
  };
  r.ingresos = r.ventas + r.comisiones;
  return r;
}

/** 'aaaa-mm' de n meses antes. */
function mesAnterior(mes, n) {
  var p = mes.split('-');
  var d = new Date(Date.UTC(+p[0], +p[1] - 1 - n, 1));
  return d.toISOString().slice(0, 7);
}

// --- Rescatar interesados, arranque, reporte y logros ------------------------------

function diasEntre(desde, hasta) {
  var a = desde.split('-'); var b = hasta.split('-');
  return Math.round((Date.UTC(+b[0], +b[1] - 1, +b[2]) - Date.UTC(+a[0], +a[1] - 1, +a[2])) / 864e5);
}

/** Interesados, agendados o en seguimiento de presentación sin contacto hace dias o más. */
function interesadosOlvidados(contactos, hoy, dias) {
  return contactos.map(function (c) {
    if (c.numeroEquivocado || c.descartado) return null;
    var interesado = ['Interesado', 'Agendado'].indexOf(c.estado) >= 0 ||
      (c.secuencia && ['Inscrito', 'No interesado'].indexOf(c.estado) < 0);
    if (!interesado) return null;
    if (c.proximoSeguimiento && c.proximoSeguimiento > hoy) return null;
    if (c.cita && c.cita.slice(0, 10) >= hoy) return null;
    var ultimo = [c.ultimoContacto, c.fechaContesto, c.secuencia].filter(Boolean).sort().pop();
    if (!ultimo) return null;
    var d = diasEntre(ultimo, hoy);
    return d >= dias ? { c: c, dias: d } : null;
  }).filter(Boolean).sort(function (a, b) { return a.dias - b.dias; });
}

/** fila = {sno, nombre, inicio, hechos: [fecha o '' por paso]} → estado del plan. */
function estadoArranque(fila, hoy) {
  var pasos = PASOS_ARRANQUE.map(function (p, i) {
    return { nombre: p[1], vence: sumarDias(fila.inicio, p[0]), hecho: fila.hechos[i] || '' };
  });
  var pendiente = pasos.filter(function (p) { return !p.hecho; })[0] || null;
  return {
    sno: fila.sno, nombre: fila.nombre, inicio: fila.inicio, pasos: pasos,
    hechos: pasos.filter(function (p) { return p.hecho; }).length,
    siguiente: pendiente ? { nombre: pendiente.nombre, vence: pendiente.vence,
      atraso: Math.max(diasEntre(pendiente.vence, hoy), 0) } : null,
    vencido: !!(pendiente && pendiente.vence <= hoy)
  };
}

/** Números de un periodo [desde, hasta] (fechas 'aaaa-mm-dd'). */
function numerosPeriodo(registros, ventas, contactos, desde, hasta) {
  var dentro = function (f) { return f && f >= desde && f <= hasta; };
  var r = registros.filter(function (x) { return dentro(x.fecha); });
  var distintos = function (estado) {
    var vistos = {};
    r.forEach(function (x) { if (x.estado === estado) vistos[x.sno || x.nombre] = true; });
    return Object.keys(vistos).length;
  };
  var v = ventas.filter(function (x) { return dentro(x.fecha); });
  var suma = function (tipo) {
    return v.filter(function (x) { return x.tipo === tipo; }).reduce(function (s, x) { return s + x.valor; }, 0);
  };
  var dias = {};
  r.forEach(function (x) { dias[x.fecha] = true; });
  var inscritosVentas = v.filter(function (x) { return x.tipo === 'Inscripción'; }).length;
  return {
    desde: desde, hasta: hasta,
    contactos: r.length,
    llamadas: r.filter(function (x) { return x.canal === 'Llamada'; }).length,
    whatsapps: r.filter(function (x) { return x.canal === 'WhatsApp'; }).length,
    conversaciones: r.filter(esConversacion).length,
    interesados: distintos('Interesado'),
    citas: distintos('Agendado'),
    presentaciones: contactos.filter(function (c) { return dentro(c.secuencia); }).length,
    inscritos: Math.max(distintos('Inscrito'), inscritosVentas),
    numeroVentas: v.filter(function (x) { return x.tipo === 'Venta'; }).length,
    ventas: suma('Venta'),
    comisiones: suma('Comisión'),
    diasActivos: Object.keys(dias).length
  };
}

/** Último día del mes 'aaaa-mm'. */
function finDeMes(mes) {
  return sumarDias(mesAnterior(mes, -1) + '-01', -1);
}

/** Tema de la idea de estado para una fecha (rota cada día). */
function temaDelDia(hoy, salto) {
  var n = diasEntre('2026-01-01', hoy) + (salto || 0);
  return TEMAS_ESTADO[((n % TEMAS_ESTADO.length) + TEMAS_ESTADO.length) % TEMAS_ESTADO.length];
}

function promptEstado(tema) {
  return 'Escribe un texto corto para un estado de WhatsApp de una persona en Colombia ' +
    'que hace networking con productos de café y bienestar. Tema: ' + tema + '.\n' +
    'Reglas: español de Colombia, cercano y positivo; máximo 50 palabras; 1 o 2 emojis; ' +
    'termina con una invitación suave a escribir. NO prometas curas, beneficios médicos ni ' +
    'cifras de ingresos; NO inventes testimonios ni nombres; sin hashtags; sin comillas. ' +
    'Responde solo con el texto.';
}

// --- Termómetro, segunda oportunidad, preguntas, tablero y resumen semanal ------------

/** Último contacto conocido ('' si nunca). */
function ultimoToque(c) {
  return [c.ultimoContacto, c.fechaContesto, c.secuencia].filter(Boolean).sort().pop() || '';
}

/**
 * Qué tan cerca está de inscribirse (0-100), o null si ya no aplica.
 * videoVisto = fecha 'aaaa-mm-dd' en que abrió el video (o '').
 */
function temperatura(c, hoy, videoVisto) {
  if (['Inscrito', 'No interesado', ESTADO_EQUIVOCADO].indexOf(c.estado) >= 0 ||
    c.numeroEquivocado || c.descartado) return null;
  var p = { 'Agendado': 50, 'Interesado': 35, 'Respondió': 15 }[c.estado] || 0;
  if (c.secuencia) p += 25;
  if (videoVisto && diasEntre(videoVisto, hoy) <= 7) p += 20;
  if (c.cita && c.cita.slice(0, 10) >= hoy) p += 15;
  var ultimo = ultimoToque(c);
  if (ultimo) {
    var d = diasEntre(ultimo, hoy);
    p += d <= 3 ? 10 : -Math.min(40, (d - 3) * 2);
  }
  p -= Math.min(15, (c.noContesto || 0) * 5);
  return Math.max(0, Math.min(100, Math.round(p)));
}

function nivelTemperatura(t) {
  return t === null || t === undefined ? '' : t >= 60 ? 'caliente' : t >= 30 ? 'tibio' : 'frío';
}

/** No interesados hace dias o más (sin la etiqueta "no volver"). */
function segundaOportunidad(contactos, hoy, dias) {
  return contactos.map(function (c) {
    if (c.estado !== 'No interesado' || c.numeroEquivocado || c.descartado) return null;
    if (etiquetasDe(c).some(function (t) { return normalizar(t) === ETIQUETA_NO_VOLVER; })) return null;
    if (c.proximoSeguimiento && c.proximoSeguimiento > hoy) return null;
    var ultimo = [c.ultimoContacto, c.fechaContesto].filter(Boolean).sort().pop();
    if (!ultimo) return null;
    var d = diasEntre(ultimo, hoy);
    return d >= dias ? { c: c, dias: d } : null;
  }).filter(Boolean).sort(function (a, b) { return a.dias - b.dias; });
}

/** Lo que se le pide a Gemini: convertir la pregunta en un filtro (sin datos personales). */
function promptPregunta(pregunta, hoy, segmentos) {
  return 'Eres el buscador de un CRM de networking en Colombia. Hoy es ' + hoy + '. ' +
    'Convierte la pregunta en un filtro JSON. No respondas otra cosa.\n' +
    'Campos (todos opcionales):\n' +
    '- fuente: "contactos" (personas) o "registros" (llamadas y WhatsApp hechos)\n' +
    '- estado: lista de ' + JSON.stringify(['Pendiente', 'No contesta'].concat(ESTADOS_CONTESTO, [ESTADO_EQUIVOCADO])) + '\n' +
    '- calificacion: lista de "A","B","C","D"\n' +
    '- ciudad, segmento, etiqueta, texto: textos\n' +
    '- sinContactoDias: número (sin contacto hace al menos esos días, o nunca)\n' +
    '- nuncaContactado, vioPresentacion, conCita: true/false\n' +
    '- desde, hasta: "aaaa-mm-dd" (en registros: fecha del registro; en contactos: último contacto)\n' +
    '- canal: "Llamada" o "WhatsApp"; resultado: "Contestó","No contestó","Respondió","Mensaje enviado"\n' +
    '- orden: "reciente", "antiguo" o "prioridad"\n' +
    '- explicacion: frase corta en español de lo que vas a buscar\n' +
    'Segmentos que existen: ' + JSON.stringify(segmentos.slice(0, 40)) + '\n' +
    'Pregunta: ' + String(pregunta).slice(0, 300);
}

/** Aplica el filtro de la pregunta. Devuelve {fuente, total, contactos, registros}. */
function aplicarPregunta(contactos, registros, f, hoy) {
  f = f || {};
  var lista = function (x) { return Array.isArray(x) ? x.map(String) : x ? [String(x)] : []; };
  var estados = lista(f.estado);
  var cal = lista(f.calificacion).map(function (x) { return x.toUpperCase(); });
  var ciudad = normalizar(f.ciudad || '');
  var segmento = normalizar(f.segmento || '');
  var etiqueta = normalizar(String(f.etiqueta || '').replace(/^#/, ''));
  var texto = normalizar(f.texto || '');
  var fecha = function (x) { return /^\d{4}-\d{2}-\d{2}$/.test(String(x || '')) ? String(x) : ''; };
  var desde = fecha(f.desde);
  var hasta = fecha(f.hasta);
  var pasa = function (c) {
    if (estados.length && estados.indexOf(c.estado || 'Pendiente') < 0) return false;
    if (cal.length && cal.indexOf(String(c.calificacion).toUpperCase()) < 0) return false;
    if (ciudad && normalizar(c.ciudad).indexOf(ciudad) < 0) return false;
    if (segmento && normalizar(c.segmento).indexOf(segmento) < 0) return false;
    if (etiqueta && !etiquetasDe(c).some(function (t) { return normalizar(t) === etiqueta; })) return false;
    if (texto && normalizar(c.nombre + ' ' + c.notas + ' ' + c.proximoPaso).indexOf(texto) < 0) return false;
    if (f.vioPresentacion === true && !c.secuencia) return false;
    if (f.conCita === true && !(c.cita && c.cita.slice(0, 10) >= hoy)) return false;
    var ultimo = ultimoToque(c);
    if (f.nuncaContactado === true && ultimo) return false;
    if (Number(f.sinContactoDias) > 0 && ultimo && diasEntre(ultimo, hoy) < Number(f.sinContactoDias)) return false;
    return true;
  };
  var base = contactos.filter(function (c) { return !c.descartado; });
  if (f.fuente === 'registros') {
    var r = registros.filter(function (x) {
      if (desde && x.fecha < desde) return false;
      if (hasta && x.fecha > hasta) return false;
      if (f.canal && x.canal !== f.canal) return false;
      if (f.resultado && x.resultado !== f.resultado) return false;
      if (estados.length && estados.indexOf(x.estado) < 0) return false;
      return true;
    });
    var snos = {};
    r.forEach(function (x) { snos[x.sno] = true; });
    var gente = base.filter(function (c) { return snos[c.sno]; });
    return { fuente: 'registros', total: gente.length, registros: r.length, contactos: gente };
  }
  var res = base.filter(function (c) {
    if (!pasa(c)) return false;
    var u = ultimoToque(c);
    if (desde && !(u && u >= desde)) return false;
    if (hasta && !(u && u <= hasta)) return false;
    return true;
  });
  if (f.orden === 'reciente' || f.orden === 'antiguo') {
    var signo = f.orden === 'reciente' ? -1 : 1;
    res.sort(function (a, b) {
      var x = ultimoToque(a), y = ultimoToque(b);
      return x === y ? 0 : (x < y ? -1 : 1) * signo;
    });
  } else {
    res.sort(compararCandidatos);
  }
  return { fuente: 'contactos', total: res.length, registros: 0, contactos: res };
}

/** Contactos y conversaciones por semana (lunes) de las últimas n semanas. */
function porSemana(registros, hoy, semanas) {
  var p = hoy.split('-');
  var dia = new Date(Date.UTC(+p[0], +p[1] - 1, +p[2])).getUTCDay();
  var lunes = sumarDias(hoy, -((dia + 6) % 7));
  var lista = [];
  for (var i = semanas - 1; i >= 0; i--) {
    var ini = sumarDias(lunes, -7 * i);
    var fin = sumarDias(ini, 6);
    var r = registros.filter(function (x) { return x.fecha >= ini && x.fecha <= fin; });
    lista.push({ semana: ddmm(ini), contactos: r.length, conversaciones: r.filter(esConversacion).length });
  }
  return lista;
}

/** Correo del resumen semanal. d = {semana, anterior, rescatar, segunda, arranque, cumples, calientes, enlace}. */
function correoResumenSemanal(d) {
  var a = d.semana, b = d.anterior;
  var flecha = function (x, y) { return x > y ? ' ⬆️' : x < y ? ' ⬇️' : ''; };
  var filas = [
    ['Contactos', a.contactos, b.contactos], ['Conversaciones', a.conversaciones, b.conversaciones],
    ['Interesados', a.interesados, b.interesados], ['Citas', a.citas, b.citas],
    ['Presentaciones', a.presentaciones, b.presentaciones], ['Inscritos', a.inscritos, b.inscritos],
    ['Ventas', a.numeroVentas, b.numeroVentas], ['Días trabajados', a.diasActivos, b.diasActivos]
  ];
  var pendientes = [];
  if (d.rescatar) pendientes.push(d.rescatar + ' interesados por rescatar (14 días o más sin contacto)');
  if (d.segunda) pendientes.push(d.segunda + ' no interesados para una segunda oportunidad');
  (d.arranque || []).forEach(function (x) { pendientes.push('Arranque de ' + x.nombre + ': ' + x.paso); });
  (d.cumples || []).forEach(function (x) { pendientes.push('🎂 ' + x.nombre + ' cumple ' + (x.dias === 0 ? 'hoy' : 'en ' + x.dias + ' días')); });
  var esc = function (t) { return String(t).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;'); };
  var texto = 'Tu semana en Mi Red (' + ddmm(a.desde) + ' al ' + ddmm(a.hasta) + ')\n\n' +
    filas.map(function (f) { return f[0] + ': ' + f[1] + ' (semana anterior ' + f[2] + ')'; }).join('\n') +
    (pendientes.length ? '\n\nPara esta semana:\n- ' + pendientes.join('\n- ') : '') +
    ((d.calientes || []).length ? '\n\nLos más cerca de inscribirse: ' + d.calientes.join(', ') : '');
  var html = '<div style="font-family:Arial,sans-serif;max-width:560px">' +
    '<h2 style="color:#3E2C23">Tu semana en Mi Red</h2><p>Del ' + ddmm(a.desde) + ' al ' + ddmm(a.hasta) + '</p>' +
    '<table style="border-collapse:collapse;width:100%">' +
    '<tr style="background:#3E2C23;color:#fff"><th align="left" style="padding:6px">Indicador</th><th style="padding:6px">Esta semana</th><th style="padding:6px">Anterior</th></tr>' +
    filas.map(function (f, i) {
      return '<tr style="background:' + (i % 2 ? '#fff' : '#F6F1E7') + '"><td style="padding:6px">' + f[0] +
        '</td><td align="center" style="padding:6px"><b>' + f[1] + '</b>' + flecha(f[1], f[2]) +
        '</td><td align="center" style="padding:6px">' + f[2] + '</td></tr>';
    }).join('') + '</table>' +
    (pendientes.length ? '<h3>Para esta semana</h3><ul>' + pendientes.map(function (x) { return '<li>' + esc(x) + '</li>'; }).join('') + '</ul>' : '') +
    ((d.calientes || []).length ? '<h3>🔥 Los más cerca de inscribirse</h3><p>' + esc(d.calientes.join(', ')) + '</p>' : '') +
    (d.enlace ? '<p><a href="' + esc(d.enlace) + '">Abrir mi hoja</a></p>' : '') +
    '<p style="color:#888;font-size:12px">Lo envía tu hoja de Mi Red cada domingo. Se apaga en la pestaña "App Mi Red".</p></div>';
  return {
    asunto: 'Tu semana en Mi Red: ' + a.contactos + ' contactos, ' + a.inscritos + ' inscritos',
    texto: texto, html: html
  };
}

/** Página que abre el video y avisa a la hoja (solo cuenta si el navegador ejecuta el script). */
function htmlVideo(nombre, url, codigo) {
  var esc = function (t) { return String(t).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;'); };
  return '<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">' +
    '<style>body{font-family:Arial,sans-serif;text-align:center;padding:40px 20px;background:#17120F;color:#fff}' +
    'a{display:inline-block;margin-top:24px;padding:16px 32px;background:#C9A227;color:#17120F;border-radius:28px;' +
    'font-size:20px;text-decoration:none;font-weight:bold}</style></head><body>' +
    '<h2>Hola' + (nombre ? ' ' + esc(nombre) : '') + ' 👋</h2><p>Aquí está el video de la presentación.</p>' +
    '<a href="' + esc(url) + '" target="_top">▶ Ver el video</a>' +
    '<script>google.script.run.withSuccessHandler(function(){try{window.top.location.href=' +
    JSON.stringify(url).replace(/</g, '\\u003c') + ';}catch(e){}}).registrarVideo(' + JSON.stringify(codigo) + ');</script>' +
    '</body></html>';
}

// --- Importar contactos del celular ---------------------------------------------

/**
 * Filas A..U para los contactos que llegan del celular, sin repetir los
 * números que ya están (últimos 10 dígitos) ni repetidos entre ellos.
 * existentes = {ultimosDiez: true}. Devuelve {filas, repetidos, sinNumero}.
 */
function filasImportadas(lista, existentes, primerSno, hoy) {
  var vistos = {};
  Object.keys(existentes || {}).forEach(function (k) { vistos[k] = true; });
  var filas = [];
  var repetidos = 0;
  var sinNumero = 0;
  var sno = primerSno;
  (lista || []).forEach(function (x) {
    var nombre = String(x.nombre || '').replace(/\s+/g, ' ').trim().slice(0, 120);
    var telefono = formatearTelefono(x.telefono);
    var digitos = telefono.replace(/\D/g, '');
    if (digitos.length < 7) { sinNumero++; return; }
    var clave = digitos.slice(-10);
    if (vistos[clave]) { repetidos++; return; }
    vistos[clave] = true;
    var otros = (x.otros || []).map(formatearTelefono).filter(function (t) {
      return t.replace(/\D/g, '').slice(-10) !== clave;
    }).slice(0, 3).join(' / ');
    var colombia = telefono.indexOf('+57') === 0 || digitos.length === 10;
    filas.push(['', '', '', String(x.segmento || SEGMENTO_IMPORTADO).slice(0, 60), nombre || telefono,
      telefono, otros, colombia ? 'Colombia' : '', '', String(x.email || '').slice(0, 120), '',
      'importado del celular ' + ddmm(hoy), 'Calificar y contactar', 'https://wa.me/' + digitos,
      String(sno++), '', '', 'Pendiente', '', '', '']);
  });
  return { filas: filas, repetidos: repetidos, sinNumero: sinNumero };
}

/** Índice de la primera fecha >= desde, o -1 si ninguna llega. */
function primeraDesde(fechas, desde) {
  for (var i = 0; i < fechas.length; i++) {
    if (fechas[i] && fechas[i] >= desde) return i;
  }
  return -1;
}

/** Normaliza texto para buscar sin tildes ni mayúsculas. */
function normalizar(texto) {
  return String(texto || '').toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
}

/** Todos los que coinciden, ordenados por prioridad. */
function coincidencias(contactos, consulta) {
  var q = normalizar(consulta).trim();
  if (q.charAt(0) === '#') {
    var etiqueta = q.slice(1).trim();
    return contactos.filter(function (c) {
      return etiquetasDe(c).some(function (t) { return normalizar(t) === etiqueta; });
    }).sort(compararCandidatos);
  }
  var digitos = q.replace(/\D/g, '');
  return contactos.filter(function (c) {
    if (!q) return true;
    if (digitos.length >= 4 && String(c.telefono).replace(/\D/g, '').indexOf(digitos) >= 0) return true;
    return normalizar(c.nombre + ' ' + c.ciudad + ' ' + c.segmento + ' ' + (c.etiquetas || '')).indexOf(q) >= 0;
  }).sort(compararCandidatos);
}

function buscarEn(contactos, consulta, limite, desde) {
  var inicio = Math.max(Number(desde) || 0, 0);
  return coincidencias(contactos, consulta).slice(inicio, inicio + (limite || 50));
}

/** Teléfono con clave de Colombia: "+57 320 328 7498". */
function formatearTelefono(telefono) {
  var d = String(telefono || '').replace(/\D/g, '');
  if (d.length === 10 && d.charAt(0) === '3') d = '57' + d;
  if (d.length === 12 && d.indexOf('57') === 0) {
    return '+57 ' + d.slice(2, 5) + ' ' + d.slice(5, 8) + ' ' + d.slice(8);
  }
  return String(telefono || '').trim();
}

// Memoria rápida (CacheService) de los contactos para "Hoy" y la búsqueda.
// Cada contacto se guarda como lista corta; se parte en trozos de < 100 KB.
var CAMPOS_CACHE = ['fila', 'prioridad', 'calificacion', 'segmento', 'nombre',
  'telefono', 'ciudad', 'sno', 'accion', 'fechaAccion', 'estado', 'ultimoContacto',
  'proximoSeguimiento', 'notas', 'bloque', 'ultimoCanal', 'llamadas', 'whatsapps',
  'noContesto', 'fechasSinRespuesta', 'fechaContesto', 'numeroEquivocado', 'proximoPaso',
  'descartado', 'cita', 'cumple', 'etiquetas', 'secuencia', 'referidoPor'];
// 6 horas (el máximo). Los cambios hechos a mano en la hoja la actualizan al
// momento (alEditar / alCambiar) y un activador la renueva antes de vencer.
var CACHE_SEGUNDOS = 21600;
var CACHE_RENOVAR_MS = 4 * 3600 * 1000;
var CACHE_MAX_BYTES = 90000;

function aCache(c) {
  return CAMPOS_CACHE.map(function (k) {
    // En las listas solo se muestran las últimas notas; la ficha lee la fila.
    return k === 'notas' ? String(c.notas || '').slice(-300) : c[k];
  });
}

function deCache(a) {
  var c = {};
  CAMPOS_CACHE.forEach(function (k, i) { c[k] = a[i]; });
  return c;
}

function bytesUtf8(texto) { return unescape(encodeURIComponent(texto)).length; }

/** Parte los contactos en trozos [{desde, hasta, json}] de < maxBytes. */
function partirEnTrozos(contactos, maxBytes) {
  var trozos = [];
  var actual = null;
  contactos.forEach(function (c) {
    var fila = JSON.stringify(aCache(c));
    var bytes = bytesUtf8(fila) + 1;
    if (!actual || actual.bytes + bytes > maxBytes) {
      actual = { desde: c.fila, hasta: c.fila, filas: [], bytes: 2 };
      trozos.push(actual);
    }
    actual.filas.push(fila);
    actual.bytes += bytes;
    actual.hasta = c.fila;
  });
  return trozos.map(function (t) {
    return { desde: t.desde, hasta: t.hasta, json: '[' + t.filas.join(',') + ']' };
  });
}

// ---------------------------------------------------------------------------
// Acceso a la hoja
// ---------------------------------------------------------------------------

function libro() { return SpreadsheetApp.getActiveSpreadsheet(); }
// La zona y las fechas convertidas se guardan durante la consulta: pedirlas
// a Google por cada celda hacía lenta la lectura de miles de filas.
var _zona = null;
var _fechasISO = {};
function zona() { return _zona || (_zona = libro().getSpreadsheetTimeZone()); }
function hoyISO() { return Utilities.formatDate(new Date(), zona(), 'yyyy-MM-dd'); }
function horaActual() { return Utilities.formatDate(new Date(), zona(), 'HH:mm'); }

function aISO(valor) {
  if (valor instanceof Date) {
    var k = valor.getTime();
    return _fechasISO[k] || (_fechasISO[k] = Utilities.formatDate(valor, zona(), 'yyyy-MM-dd'));
  }
  var t = String(valor || '').trim();
  var m = t.match(/^(\d{1,2})\/(\d{1,2})\/(\d{4})$/);
  if (m) return m[3] + '-' + ('0' + m[2]).slice(-2) + '-' + ('0' + m[1]).slice(-2);
  return /^\d{4}-\d{2}-\d{2}$/.test(t) ? t : '';
}

/** Fecha en el formato de la hoja; la hoja la convierte en fecha real. */
function aFechaHoja(iso) {
  if (!iso) return '';
  var p = iso.split('-');
  return p[2] + '/' + p[1] + '/' + p[0];
}

/** Las columnas que existen (la AF se agrega al descartar el primero). */
function columnasALeer(h) { return Math.min(TOTAL_COLUMNAS, h.getMaxColumns()); }

/** Crea "Contactos calificados" con sus encabezados si la hoja es nueva. */
function asegurarHojaContactos() {
  var h = libro().getSheetByName(HOJA_CONTACTOS);
  if (h) return h;
  var primera = libro().getSheets().length === 1 ? libro().getSheets()[0] : null;
  // Hoja recién creada: se usa la pestaña vacía "Hoja 1" en vez de dejarla sobrando.
  if (primera && primera.getLastRow() === 0) {
    h = primera.setName(HOJA_CONTACTOS);
  } else {
    h = libro().insertSheet(HOJA_CONTACTOS, 0);
  }
  h.getRange(1, 1, 1, ENCABEZADO_BASE.length).setValues([ENCABEZADO_BASE])
    .setFontWeight('bold').setBackground('#d9d2e9');
  h.setFrozenRows(1);
  return h;
}

/** Crea la pestaña Mensajes con el mensaje inicial si no existe. */
function asegurarHojaMensajes() {
  if (libro().getSheetByName(HOJA_MENSAJES)) return;
  var h = libro().insertSheet(HOJA_MENSAJES);
  h.getRange(1, 1, 4, 2).setValues([
    ['Mensajes de WhatsApp', ''],
    ['{nombre} se cambia por el primer nombre. Agrega una fila por segmento (columna D de Contactos calificados).', ''],
    ['Segmento', 'Mensaje'],
    ['Otro', MENSAJE_OTRO]
  ]);
  h.getRange(3, 1, 1, 2).setFontWeight('bold').setBackground('#fce5cd');
  h.setColumnWidth(2, 600);
}

function hojaContactos() {
  var h = libro().getSheetByName(HOJA_CONTACTOS);
  if (!h) throw new Error('No existe la pestaña "' + HOJA_CONTACTOS + '"');
  return h;
}

function filaAContacto(fila, v) {
  var g = function (campo) { return v[COL[campo] - 1]; };
  var prioridad = g('prioridad');
  return {
    fila: fila,
    prioridad: prioridad === '' ? '' : Number(prioridad),
    calificacion: String(g('calificacion')),
    segmento: String(g('segmento')),
    nombre: String(g('nombre')).trim(),
    telefono: String(g('telefono')),
    ciudad: String(g('ciudad')),
    linkWa: String(g('linkWa')),
    sno: String(g('sno')),
    accion: String(g('accion')),
    fechaAccion: aISO(g('fechaAccion')),
    estado: String(g('estado')),
    ultimoContacto: aISO(g('ultimoContacto')),
    proximoSeguimiento: aISO(g('proximoSeguimiento')),
    notas: String(g('notas')),
    bloque: aISO(g('bloque')),
    ultimoCanal: String(g('ultimoCanal')),
    llamadas: Number(g('llamadas')) || 0,
    whatsapps: Number(g('whatsapps')) || 0,
    noContesto: Number(g('noContesto')) || 0,
    fechasSinRespuesta: String(g('fechasSinRespuesta')),
    fechaContesto: aISO(g('fechaContesto')),
    numeroEquivocado: String(g('numeroEquivocado')).toLowerCase() === 'sí' ||
      String(g('estado')) === ESTADO_EQUIVOCADO,
    proximoPaso: String(g('proximoPaso')),
    descartado: String(g('descartado') || '').trim().toLowerCase() === 'sí',
    cita: aFechaHora(g('cita')),
    cumple: aCumple(g('cumple')),
    etiquetas: String(g('etiquetas') || '').trim(),
    secuencia: aISO(g('secuencia')),
    referidoPor: String(g('referidoPor') === undefined ? '' : g('referidoPor')).trim()
  };
}

/** Cumpleaños de la hoja (texto o fecha) → 'dd/mm'. */
function aCumple(valor) {
  if (valor instanceof Date) return Utilities.formatDate(valor, zona(), 'dd/MM');
  return normalizarCumple(valor);
}

/** Fecha y hora de la hoja → 'aaaa-mm-dd HH:mm' (o ''). */
function aFechaHora(valor) {
  if (valor instanceof Date) return Utilities.formatDate(valor, zona(), 'yyyy-MM-dd HH:mm');
  var t = String(valor || '').trim();
  var m = t.match(/^(\d{1,2})\/(\d{1,2})\/(\d{4})\s+(\d{1,2}):(\d{2})/);
  if (m) return m[3] + '-' + ('0' + m[2]).slice(-2) + '-' + ('0' + m[1]).slice(-2) + ' ' + ('0' + m[4]).slice(-2) + ':' + m[5];
  return /^\d{4}-\d{2}-\d{2} \d{2}:\d{2}$/.test(t) ? t : '';
}

function leerContactos() {
  var h = hojaContactos();
  var ultima = h.getLastRow();
  if (ultima < 2) return [];
  var valores = h.getRange(2, 1, ultima - 1, columnasALeer(h)).getValues();
  var contactos = [];
  for (var i = 0; i < valores.length; i++) {
    var c = filaAContacto(i + 2, valores[i]);
    if (c.nombre || c.telefono) contactos.push(c);
  }
  return contactos;
}

/**
 * Contactos para "Hoy" y la búsqueda: de la memoria rápida si está (los
 * cambios hechos a mano en la hoja aparecen en máximo 5 minutos); si no,
 * se leen de la hoja y se guardan.
 */
function contactosRapidos() {
  try {
    var cache = CacheService.getScriptCache();
    var meta = cache.get('contactos:meta');
    if (meta) {
      meta = JSON.parse(meta);
      var claves = meta.trozos.map(function (t, i) { return 'contactos:' + meta.v + ':' + i; });
      var datos = cache.getAll(claves);
      if (claves.every(function (k) { return datos[k]; })) {
        var lista = [];
        claves.forEach(function (k) {
          JSON.parse(datos[k]).forEach(function (a) { lista.push(deCache(a)); });
        });
        return lista;
      }
    }
  } catch (e) {
    console.warn('Memoria rápida no disponible: ' + e);
  }
  var contactos = leerContactos();
  guardarCache(contactos);
  return contactos;
}

function guardarCache(contactos) {
  try {
    var trozos = partirEnTrozos(contactos, CACHE_MAX_BYTES);
    var v = String(Date.now());
    var valores = {};
    trozos.forEach(function (t, i) { valores['contactos:' + v + ':' + i] = t.json; });
    var cache = CacheService.getScriptCache();
    cache.putAll(valores, CACHE_SEGUNDOS);
    cache.put('contactos:meta', JSON.stringify({
      v: v, trozos: trozos.map(function (t) { return [t.desde, t.hasta]; })
    }), CACHE_SEGUNDOS);
  } catch (e) {
    console.warn('No se pudo guardar la memoria rápida: ' + e);
    olvidarCache();
  }
}

function olvidarCache() {
  try { CacheService.getScriptCache().remove('contactos:meta'); } catch (e) { /* nada */ }
}

/** Actualiza en la memoria rápida un contacto que la app acaba de cambiar. */
function actualizarCache(c) {
  try {
    var cache = CacheService.getScriptCache();
    var meta = cache.get('contactos:meta');
    if (!meta) return;
    meta = JSON.parse(meta);
    for (var i = 0; i < meta.trozos.length; i++) {
      if (c.fila < meta.trozos[i][0] || c.fila > meta.trozos[i][1]) continue;
      var clave = 'contactos:' + meta.v + ':' + i;
      var json = cache.get(clave);
      if (!json) { olvidarCache(); return; }
      var filas = JSON.parse(json);
      var hallada = false;
      for (var j = 0; j < filas.length; j++) {
        if (filas[j][0] === c.fila) { filas[j] = aCache(c); hallada = true; break; }
      }
      if (!hallada) { olvidarCache(); return; }
      var nuevo = JSON.stringify(filas);
      if (bytesUtf8(nuevo) > 99000) { olvidarCache(); return; }
      cache.put(clave, nuevo, CACHE_SEGUNDOS);
      return;
    }
    olvidarCache();
  } catch (e) {
    olvidarCache();
  }
}

/**
 * Activador "al editar" (instalable; no choca con otro onEdit de la hoja):
 * un cambio hecho a mano en Contactos calificados se copia a la memoria
 * rápida, así la app lo ve al instante sin releer toda la hoja.
 */
function alEditar(e) {
  try {
    if (!e || !e.range || e.range.getSheet().getName() !== HOJA_CONTACTOS) return;
    var desde = Math.max(e.range.getRow(), 2);
    var hasta = e.range.getLastRow();
    if (hasta < desde) return;
    if (hasta - desde > 30) { olvidarCache(); return; }
    for (var f = desde; f <= hasta; f++) {
      var c = leerFila(f);
      if (!c || !(c.nombre || c.telefono)) { olvidarCache(); return; }
      actualizarCache(c);
    }
  } catch (err) {
    olvidarCache();
  }
}

/** Activador "al cambiar": filas o columnas agregadas o borradas a mano. */
function alCambiar(e) {
  if (e && e.changeType === 'EDIT') return; // eso lo cubre alEditar
  olvidarCache();
}

/** Cada hora: si la memoria rápida falta o va a vencer, se vuelve a llenar (la app no espera). */
function calentarCache() {
  try {
    var meta = CacheService.getScriptCache().get('contactos:meta');
    if (meta && Date.now() - Number(JSON.parse(meta).v) < CACHE_RENOVAR_MS) return;
  } catch (e) { /* se llena abajo */ }
  guardarCache(leerContactos());
}

/** Escribe solo los campos cambiados, sin tocar la columna V (fórmula). */
function escribirCambios(fila, cambios) {
  var h = hojaContactos();
  Object.keys(cambios).forEach(function (campo) {
    var col = COL[campo];
    if (!col || col === COL.nivel) return;
    var valor = cambios[campo];
    if (CAMPOS_FECHA.indexOf(campo) >= 0) valor = aFechaHoja(valor);
    if (campo === 'cumple') {
      h.getRange(fila, col).setNumberFormat('@').setValue(valor);
      return;
    }
    if (campo === 'cita') {
      var celda = h.getRange(fila, col);
      if (valor) {
        celda.setValue(Utilities.parseDate(valor, zona(), 'yyyy-MM-dd HH:mm'))
          .setNumberFormat('dd/mm/yyyy hh:mm');
      } else {
        celda.setValue('');
      }
      return;
    }
    h.getRange(fila, col).setValue(valor);
  });
}

/** Copia del contacto con los cambios ya aplicados (sin releer la hoja). */
function conCambios(c, cambios) {
  var nuevo = {};
  Object.keys(c).forEach(function (k) { nuevo[k] = c[k]; });
  Object.keys(cambios).forEach(function (k) { nuevo[k] = cambios[k]; });
  nuevo.numeroEquivocado = c.numeroEquivocado || cambios.numeroEquivocado === 'Sí';
  if ('descartado' in cambios) nuevo.descartado = cambios.descartado === true || cambios.descartado === 'Sí';
  return nuevo;
}

/** Lee solo la fila del contacto (rápido); si se movió, la busca por SNo. */
function leerFila(fila) {
  var h = hojaContactos();
  if (!(fila >= 2 && fila <= h.getLastRow())) return null;
  return filaAContacto(fila, h.getRange(fila, 1, 1, columnasALeer(h)).getValues()[0]);
}

function buscarContacto(sno, fila) {
  var c = leerFila(Number(fila));
  if (c && c.sno === String(sno)) return c;
  var h = hojaContactos();
  if (h.getLastRow() < 2) return null;
  var snos = h.getRange(2, COL.sno, h.getLastRow() - 1, 1).getValues();
  for (var i = 0; i < snos.length; i++) {
    if (String(snos[i][0]) === String(sno)) return leerFila(i + 2);
  }
  return null;
}

function buscarPorSno(contactos, sno, fila) {
  var porFila = contactos.filter(function (c) { return c.fila === Number(fila); })[0];
  if (porFila && porFila.sno === String(sno)) return porFila;
  return contactos.filter(function (c) { return c.sno === String(sno); })[0];
}

var _config = null;
function leerConfig() {
  if (_config) return _config;
  var config = {};
  Object.keys(CONFIG_POR_DEFECTO).forEach(function (k) { config[k] = CONFIG_POR_DEFECTO[k]; });
  var h = libro().getSheetByName(HOJA_CONFIG);
  if (h && h.getLastRow() >= 2) {
    h.getRange(2, 1, h.getLastRow() - 1, 2).getValues().forEach(function (r) {
      if (r[0] !== '' && r[1] !== '') config[String(r[0])] = r[1];
    });
  }
  _config = config;
  return config;
}

function tamanoBloque() {
  var n = Number(leerConfig()['Tamaño del bloque diario']);
  return n > 0 ? Math.round(n) : 25;
}

function leerRegistros(desde) {
  var h = libro().getSheetByName(HOJA_REGISTRO);
  if (!h || h.getLastRow() < 2) return [];
  var primera = 2;
  if (desde) {
    // Primero solo la columna de fechas (rápido) y después las filas desde la
    // primera de ese día en adelante, no todo el registro.
    var fechas = h.getRange(2, 1, h.getLastRow() - 1, 1).getValues();
    var i = primeraDesde(fechas.map(function (r) { return aISO(r[0]); }), desde);
    if (i < 0) return [];
    primera = i + 2;
  }
  var total = h.getLastRow() - primera + 1;
  // La hora se lee como se ve (la hoja puede haberla convertido en hora).
  var horas = h.getRange(primera, 2, total, 1).getDisplayValues();
  return h.getRange(primera, 1, total, ENCABEZADO_REGISTRO.length).getValues()
    .map(function (r, i) {
      return {
        fecha: aISO(r[0]), hora: String(horas[i][0]), sno: String(r[2]), nombre: String(r[3]),
        telefono: String(r[4]), canal: String(r[5]), resultado: String(r[6]),
        estado: String(r[7]), nota: String(r[8]), proximoPaso: String(r[9]),
        proximaFecha: aISO(r[10])
      };
    })
    .filter(function (r) { return !desde || r.fecha >= desde; });
}

var _mensajes = null;
function mensajesPorSegmento() {
  if (_mensajes) return _mensajes;
  var h = libro().getSheetByName(HOJA_MENSAJES);
  var mapa = {};
  if (h && h.getLastRow() >= 4) {
    h.getRange(4, 1, h.getLastRow() - 3, 2).getValues().forEach(function (r) {
      if (r[0]) mapa[String(r[0])] = String(r[1]);
    });
  }
  _mensajes = mapa;
  return mapa;
}

function mensajePara(c, mensajes) {
  var plantilla = mensajes[c.segmento] || mensajes['Otro'] || 'Hola {nombre}, ¿cómo estás?';
  return plantilla.replace(/\{nombre\}/g, primerNombre(c.nombre));
}

/** Plantillas por situación: {etiqueta: texto}. */
function mensajesPorSituacion(mensajes) {
  var mapa = {};
  Object.keys(mensajes).forEach(function (k) {
    if (k.indexOf(PREFIJO_SITUACION) === 0) mapa[k.slice(PREFIJO_SITUACION.length)] = mensajes[k];
  });
  return mapa;
}

/** Agrega a la pestaña Mensajes las situaciones que falten (una sola vez). */
function asegurarMensajesSituacion() {
  var props = PropertiesService.getScriptProperties();
  if (props.getProperty('MENSAJES_SITUACION_V5') === '1') return;
  var h = libro().getSheetByName(HOJA_MENSAJES);
  if (!h) return;
  var existentes = mensajesPorSegmento();
  var todas = MENSAJES_SITUACION.map(function (m) { return [PREFIJO_SITUACION + m[0], m[1]]; })
    .concat(MENSAJES_EVENTO.map(function (m) { return [PREFIJO_EVENTO + m[0], m[1]]; }));
  var faltan = todas.filter(function (m) { return existentes[m[0]] === undefined; });
  if (faltan.length) {
    h.getRange(Math.max(h.getLastRow(), 3) + 1, 1, faltan.length, 2).setValues(faltan);
    _mensajes = null;
  }
  props.setProperty('MENSAJES_SITUACION_V5', '1');
}

/** Lo que la app recibe de cada contacto. */
function paraApp(c, mensajes) {
  return {
    fila: c.fila, sno: c.sno, nombre: c.nombre, telefono: c.telefono,
    ciudad: c.ciudad, segmento: c.segmento, calificacion: c.calificacion,
    prioridad: c.prioridad === '' ? null : c.prioridad, estado: c.estado,
    accion: c.accion, ultimoContacto: c.ultimoContacto,
    proximoSeguimiento: c.proximoSeguimiento, notas: c.notas.slice(-1500),
    bloque: c.bloque, ultimoCanal: c.ultimoCanal, llamadas: c.llamadas,
    whatsapps: c.whatsapps, noContesto: c.noContesto,
    fechasSinRespuesta: c.fechasSinRespuesta, fechaContesto: c.fechaContesto,
    numeroEquivocado: c.numeroEquivocado, proximoPaso: c.proximoPaso,
    descartado: !!c.descartado,
    cita: c.cita || '',
    cumple: c.cumple || '',
    etiquetas: etiquetasDe(c),
    secuencia: c.secuencia || '',
    referidoPor: c.referidoPor || '',
    primerNombre: primerNombre(c.nombre),
    sugerencia: sugerenciaPara(c, hoyISO()),
    mensaje: mensajes ? mensajePara(c, mensajes) : ''
  };
}

// ---------------------------------------------------------------------------
// Tareas diarias
// ---------------------------------------------------------------------------

/** Arma el bloque de hoy (lo ejecuta un activador cada madrugada). */
function prepararDia() {
  var lock = LockService.getScriptLock();
  lock.waitLock(30000);
  try {
    var hoy = hoyISO();
    var ayer = sumarDias(hoy, -1);
    var contactos = leerContactos();
    // Primero se cierra el día anterior (antes de mover su bloque a hoy).
    if (!filaDiario(ayer)) registrarDia(ayer, contactos);
    var cambios = asignarBloques(contactos, hoy, tamanoBloque());
    if (cambios.length) {
      var h = hojaContactos();
      var columna = h.getRange(2, COL.bloque, h.getLastRow() - 1, 1).getValues();
      cambios.forEach(function (x) { columna[x.fila - 2][0] = aFechaHoja(x.bloque); });
      h.getRange(2, COL.bloque, columna.length, 1).setValues(columna);
      var porFila = {};
      cambios.forEach(function (x) { porFila[x.fila] = x.bloque; });
      contactos.forEach(function (c) { if (porFila[c.fila]) c.bloque = porFila[c.fila]; });
    }
    guardarCache(contactos);
    PropertiesService.getScriptProperties().setProperty('ULTIMA_PREPARACION', hoy);
    return cambios.length;
  } finally {
    lock.releaseLock();
  }
}

function asegurarDiaPreparado() {
  if (PropertiesService.getScriptProperties().getProperty('ULTIMA_PREPARACION') !== hoyISO()) {
    prepararDia();
  }
}

function filaDiario(fecha) {
  var h = libro().getSheetByName(HOJA_DIARIO);
  if (!h || h.getLastRow() < 2) return 0;
  var fechas = h.getRange(2, 1, h.getLastRow() - 1, 1).getValues();
  for (var i = 0; i < fechas.length; i++) {
    if (aISO(fechas[i][0]) === fecha) return i + 2;
  }
  return 0;
}

/** Escribe (o actualiza) la fila del día en "Registro diario IA". */
function registrarDia(fecha, contactos) {
  fecha = fecha || hoyISO();
  var registros = leerRegistros(sumarDias(fecha, -6));
  var s = estadisticasDelDia(registros, contactos || leerContactos(), fecha);
  s.semana = resumenSemana(registros, fecha);
  var resumen = s.llamadas + s.whatsapps > 0 ? (resumirConGemini(s) || resumenSinIA(s)) : resumenSinIA(s);
  var fila = [aFechaHoja(fecha), s.bloqueAsignado, s.contactadosBloque, s.pasanAlSiguiente,
    s.llamadas, s.whatsapps, s.contestaron, s.noContestaron, s.equivocados,
    s.interesados, resumen];
  var h = libro().getSheetByName(HOJA_DIARIO);
  var existente = filaDiario(fecha);
  if (existente) h.getRange(existente, 1, 1, fila.length).setValues([fila]);
  else h.appendRow(fila);
  return { estadisticas: s, resumen: resumen };
}

function registrarHoy() { return registrarDia(hoyISO()); }

function resumirConGemini(s) {
  return llamarGemini(promptResumen(s), { temperature: 0.4 });
}

/** Llama a Gemini con la clave guardada; devuelve el texto o null. */
// Por qué falló la última llamada a Gemini (para mostrarlo en la app).
var _errorGemini = '';

function mensajeGemini() {
  return _errorGemini || 'Gemini no respondió. Inténtalo de nuevo en un momento.';
}

/** Explica en español un error de Gemini (sin la clave). */
function explicarErrorGemini(codigo, cuerpo, modelo) {
  var detalle = '';
  try { detalle = String((JSON.parse(cuerpo).error || {}).message || ''); } catch (e) { detalle = String(cuerpo || ''); }
  var d = detalle.toLowerCase();
  if (/api[_ ]key|api key not valid|invalid api key/.test(d) || (codigo === 400 && /key/.test(d))) {
    return 'La clave de Gemini no es válida. Crea una nueva en Google AI Studio y guárdala con el menú de la hoja Mi Red App → 2. Guardar clave de Gemini.';
  }
  if (codigo === 429) {
    return 'Se acabó por ahora la cuota gratis de Gemini (por minuto o por día). Espera un rato y vuelve a intentarlo.';
  }
  if (codigo === 404 || /not found/.test(d)) {
    return 'Tu clave de Gemini no tiene disponible el modelo "' + modelo + '" y no encontré otro para usar. ' +
      'Revisa la clave en Google AI Studio. (Google dijo: ' + detalle.slice(0, 120) + ')';
  }
  if (codigo === 403) {
    return 'Tu clave no tiene permiso para usar Gemini. Crea una clave nueva en Google AI Studio y guárdala de nuevo.';
  }
  if (codigo >= 500) return 'Los servidores de Gemini están ocupados. Inténtalo de nuevo en un momento.';
  return 'Gemini respondió con un error (' + codigo + '): ' + detalle.slice(0, 160);
}

/**
 * De la lista de modelos de la clave (respuesta de ListModels), el mejor
 * "flash" estable que genere texto; si no hay, cualquier Gemini que genere texto.
 */
function elegirModeloGemini(modelos) {
  var aptos = (modelos || []).filter(function (m) {
    var n = String(m.name || '').replace(/^models\//, '');
    return /^gemini-/.test(n) && (m.supportedGenerationMethods || []).indexOf('generateContent') >= 0 &&
      !/(image|tts|audio|live|embed|vision|robotics|computer)/.test(n);
  }).map(function (m) {
    var n = String(m.name).replace(/^models\//, '');
    var v = parseFloat((n.match(/^gemini-(\d+(?:\.\d+)?)/) || [0, 0])[1]) || 0;
    var puntos = v * 10 + (/flash/.test(n) ? 100 : 0) - (/lite/.test(n) ? 50 : 0) -
      (/(preview|exp)/.test(n) ? 30 : 0) - (/-\d{3,}$/.test(n) ? 1 : 0);
    return { nombre: n, puntos: puntos };
  }).sort(function (a, b) { return b.puntos - a.puntos; });
  return aptos.length ? aptos[0].nombre : '';
}

/** Pregunta a Google qué modelos puede usar la clave y elige uno. */
function buscarModeloGemini(clave) {
  try {
    var r = UrlFetchApp.fetch('https://generativelanguage.googleapis.com/v1beta/models?pageSize=1000',
      { muteHttpExceptions: true, headers: { 'x-goog-api-key': clave } });
    if (r.getResponseCode() !== 200) return '';
    return elegirModeloGemini(JSON.parse(r.getContentText()).models);
  } catch (e) {
    return '';
  }
}

/** Guarda el modelo en la pestaña "App Mi Red". */
function guardarModeloGemini(modelo) {
  var h = crearHoja(HOJA_CONFIG, ['Ajuste', 'Valor'], '#fce5cd');
  var filas = h.getLastRow() >= 2 ? h.getRange(2, 1, h.getLastRow() - 1, 1).getValues() : [];
  for (var i = 0; i < filas.length; i++) {
    if (String(filas[i][0]) === 'Modelo de Gemini') { h.getRange(i + 2, 2).setValue(modelo); _config = null; return; }
  }
  h.appendRow(['Modelo de Gemini', modelo]);
  _config = null;
}

/** Opciones de generación. Los modelos "flash" no piensan (así no gastan las palabras en pensar). */
function configGemini(opciones, modelo) {
  var config = { temperature: opciones.temperature, maxOutputTokens: 8192 };
  if (opciones.json) config.responseMimeType = 'application/json';
  if (/flash/i.test(modelo)) config.thinkingConfig = { thinkingBudget: 0 };
  return config;
}

function llamarGemini(prompt, opciones) {
  _errorGemini = '';
  var clave = PropertiesService.getScriptProperties().getProperty('GEMINI_API_KEY');
  if (!clave) return null;
  var modelo = String(leerConfig()['Modelo de Gemini'] || 'gemini-2.5-flash').trim();
  var config = configGemini(opciones, modelo);
  try {
    var r = pedirGemini(clave, modelo, prompt, config);
    // El modelo no acepta "sin pensar": se repite sin esa opción.
    if (r.codigo === 400 && config.thinkingConfig && /thinking/i.test(r.cuerpo)) {
      delete config.thinkingConfig;
      r = pedirGemini(clave, modelo, prompt, config);
    }
    // El modelo ya no existe para esta clave: se busca otro y se guarda.
    if (r.codigo === 404 || (r.codigo === 400 && /not found|not supported for generateContent/i.test(r.cuerpo))) {
      var otro = buscarModeloGemini(clave);
      if (otro && otro !== modelo) {
        console.log('Modelo de Gemini cambiado: ' + modelo + ' → ' + otro);
        modelo = otro;
        config = configGemini(opciones, modelo);
        r = pedirGemini(clave, modelo, prompt, config);
        if (r.codigo === 400 && config.thinkingConfig && /thinking/i.test(r.cuerpo)) {
          delete config.thinkingConfig;
          r = pedirGemini(clave, modelo, prompt, config);
        }
        if (r.codigo === 200) guardarModeloGemini(modelo);
      }
    }
    if (r.codigo !== 200) {
      console.warn('Gemini respondió ' + r.codigo + ': ' + r.cuerpo.slice(0, 300));
      _errorGemini = explicarErrorGemini(r.codigo, r.cuerpo, modelo);
      return null;
    }
    var datos = JSON.parse(r.cuerpo);
    var candidato = (datos.candidates || [])[0] || {};
    var partes = (candidato.content || {}).parts || [];
    var texto = partes.filter(function (p) { return !p.thought; })
      .map(function (p) { return p.text || ''; }).join('').trim();
    if (!texto) {
      var razon = candidato.finishReason || ((datos.promptFeedback || {}).blockReason) || 'sin texto';
      console.warn('Gemini no devolvió texto: ' + razon);
      _errorGemini = razon === 'SAFETY' || (datos.promptFeedback || {}).blockReason
        ? 'Gemini no quiso responder esa pregunta. Prueba con otras palabras.'
        : 'Gemini no devolvió respuesta (' + razon + '). Inténtalo de nuevo.';
    }
    return texto || null;
  } catch (e) {
    console.warn('No se pudo llamar a Gemini: ' + e);
    _errorGemini = 'No se pudo conectar con Gemini: ' + String(e && e.message ? e.message : e).slice(0, 120);
    return null;
  }
}

function pedirGemini(clave, modelo, prompt, config) {
  var respuesta = UrlFetchApp.fetch(
    'https://generativelanguage.googleapis.com/v1beta/models/' + encodeURIComponent(modelo) + ':generateContent',
    {
      method: 'post', contentType: 'application/json', muteHttpExceptions: true,
      headers: { 'x-goog-api-key': clave },
      payload: JSON.stringify({
        contents: [{ role: 'user', parts: [{ text: prompt }] }],
        generationConfig: config
      })
    });
  return { codigo: respuesta.getResponseCode(), cuerpo: String(respuesta.getContentText() || '') };
}

// ---------------------------------------------------------------------------
// API para la app (aplicación web)
// ---------------------------------------------------------------------------

function doGet(e) {
  var p = e && e.parameter ? e.parameter : {};
  if (p.v) return paginaVideo(String(p.v));
  return responder(p);
}

function doPost(e) {
  var datos = {};
  try { datos = JSON.parse(e.postData.contents); } catch (err) { datos = {}; }
  return responder(datos);
}

function responder(datos) {
  var salida;
  try {
    var token = PropertiesService.getScriptProperties().getProperty('APP_TOKEN');
    if (!token || datos.token !== token) throw new Error('Token inválido');
    salida = { ok: true, datos: ejecutarUnaVez(String(datos.accion || ''), datos) };
  } catch (e) {
    salida = { ok: false, error: String(e && e.message ? e.message : e) };
  }
  return ContentService.createTextOutput(JSON.stringify(salida))
    .setMimeType(ContentService.MimeType.JSON);
}

function ejecutar(accion, d) {
  switch (accion) {
    case 'hoy': return accionHoy();
    case 'buscar': return accionBuscar(d.q, d.limite, d.desde, d.conTotal);
    case 'contacto': return accionContacto(d.sno, d.fila);
    case 'registrar': return conBloqueo(function () { return accionRegistrar(d); });
    case 'agregar': return conBloqueo(function () { return accionAgregar(d); });
    case 'porCalificar': return accionPorCalificar(d.desde, d.limite);
    case 'calificar': return conBloqueo(function () { return accionCalificar(d); });
    case 'deshacerCalificacion': return conBloqueo(function () { return accionDeshacerCalificacion(d); });
    case 'noInteresado': return conBloqueo(function () { return accionNoInteresado(d); });
    case 'borrar': return conBloqueo(function () { return accionBorrar(d); });
    case 'descartar': return conBloqueo(function () { return accionDescartar(d); });
    case 'restaurar': return conBloqueo(function () { return accionRestaurar(d); });
    case 'avance': return accionAvance();
    case 'agendar': return conBloqueo(function () { return accionAgendar(d); });
    case 'sugerirCalificacion': return accionSugerirCalificacion(d);
    case 'interpretarNota': return accionInterpretarNota(d);
    case 'importar': return conBloqueo(function () { return accionImportar(d); });
    case 'rescatar': return accionRescatar();
    case 'segundaOportunidad': return accionSegundaOportunidad();
    case 'termometro': return accionTermometro();
    case 'enlaceVideo': return conBloqueo(function () { return accionEnlaceVideo(d); });
    case 'videos': return accionVideos();
    case 'preguntar': return accionPreguntar(d);
    case 'tablero': return actualizarTablero();
    case 'resumenSemanal': return enviarResumenSemanal(true);
    case 'socios': return accionSocios();
    case 'socio': return accionSocio(d);
    case 'guardarSocio': return conBloqueo(function () { return accionGuardarSocio(d); });
    case 'agregarSeguimientosSocio': return conBloqueo(function () { return accionAgregarSeguimientosSocio(d); });
    case 'seguimientoSocio': return conBloqueo(function () { return accionSeguimientoSocio(d); });
    case 'produccionSocio': return conBloqueo(function () { return accionProduccionSocio(d); });
    case 'interpretarSocios': return accionInterpretarSocios(d);
    case 'aplicarPlanSocios': return conBloqueo(function () { return accionAplicarPlanSocios(d); });
    case 'competencia': return accionCompetencia(d);
    case 'planRango': return accionPlanRango();
    case 'misPuntos': return conBloqueo(function () { return accionMisPuntos(d); });
    case 'recompra': return conBloqueo(function () { return accionRecompra(d); });
    case 'confirmarCita': return conBloqueo(function () { return accionConfirmarCita(d); });
    case 'objeciones': return accionObjeciones();
    case 'responderObjecion': return accionResponderObjecion(d);
    case 'guardarObjecion': return conBloqueo(function () { return accionGuardarObjecion(d); });
    case 'usarObjecion': return conBloqueo(function () { return accionUsarObjecion(d); });
    case 'acciones': return accionAcciones(d);
    case 'guardarAccion': return conBloqueo(function () { return accionGuardarAccion(d); });
    case 'hacerAccion': return conBloqueo(function () { return accionHacerAccion(d); });
    case 'borrarAccion': return conBloqueo(function () { return accionBorrarAccion(d); });
    case 'marcarCliente': return conBloqueo(function () { return accionMarcarCliente(d); });
    case 'agregarReferidos': return conBloqueo(function () { return accionAgregarReferidos(d); });
    case 'referidos': return accionReferidos();
    case 'testimonios': return accionTestimonios();
    case 'guardarTestimonio': return conBloqueo(function () { return accionGuardarTestimonio(d); });
    case 'borrarTestimonio': return conBloqueo(function () { return accionBorrarTestimonio(d); });
    case 'sugerirTestimonios': return accionSugerirTestimonios(d);
    case 'usarTestimonio': return conBloqueo(function () { return accionUsarTestimonio(d); });
    case 'inventario': return accionInventario();
    case 'ajustarInventario': return conBloqueo(function () { return accionAjustarInventario(d); });
    case 'borrarInventario': return conBloqueo(function () { return accionBorrarInventario(d); });
    case 'ciudades': return accionCiudades();
    case 'viaje': return accionViaje(d);
    case 'segmentos': return accionSegmentos();
    case 'sociosQuietos': return accionSociosQuietos();
    case 'escribiSocio': return conBloqueo(function () { return accionEscribiSocio(d); });
    case 'mensajeReactivar': return accionMensajeReactivar(d);
    case 'ideaEstado': return accionIdeaEstado(d);
    case 'arranque': return accionArranque();
    case 'iniciarArranque': return conBloqueo(function () { return accionIniciarArranque(d); });
    case 'marcarArranque': return conBloqueo(function () { return accionMarcarArranque(d); });
    case 'reporteMes': return accionReporteMes(d);
    case 'logros': return accionLogros();
    case 'cumple': return conBloqueo(function () { return accionCumple(d); });
    case 'etiquetar': return conBloqueo(function () { return accionEtiquetar(d); });
    case 'etiquetas': return contarEtiquetas(contactosRapidos()).slice(0, 60);
    case 'iniciarSecuencia': return conBloqueo(function () { return accionIniciarSecuencia(d); });
    case 'resumenContacto': return accionResumenContacto(d);
    case 'ventas': return accionVentas();
    case 'registrarVenta': return conBloqueo(function () { return accionRegistrarVenta(d); });
    case 'guardarAjuste': return conBloqueo(function () { return accionGuardarAjuste(d); });
    case 'catalogo': return accionCatalogo();
    case 'guardarProducto': return conBloqueo(function () { return accionGuardarProducto(d); });
    case 'copiaSeguridad': return conBloqueo(function () { return copiaSeguridad(); });
    case 'eventos': return accionEventos();
    case 'evento': return accionEvento(d.id);
    case 'crearEvento': return conBloqueo(function () { return accionCrearEvento(d); });
    case 'invitar': return conBloqueo(function () { return accionInvitar(d); });
    case 'estadoInvitado': return conBloqueo(function () { return accionEstadoInvitado(d); });
    case 'limpieza': return accionLimpieza(d);
    case 'corregirFormato': return conBloqueo(function () { return accionCorregirFormato(d); });
    case 'cambiarTelefono': return conBloqueo(function () { return accionCambiarTelefono(d); });
    case 'unirDuplicados': return conBloqueo(function () { return accionUnirDuplicados(d); });
    case 'ignorarLimpieza': return accionIgnorarLimpieza(d);
    case 'diario': return accionDiario();
    case 'resumir': return conBloqueo(function () { return registrarHoy(); });
    case 'ping': return {
      hoja: libro().getName(), hoy: hoyISO(), tamanoBloque: tamanoBloque(),
      gemini: !!PropertiesService.getScriptProperties().getProperty('GEMINI_API_KEY'),
      ultimaCopia: PropertiesService.getScriptProperties().getProperty('ULTIMA_COPIA') || '',
      segmentos: Object.keys(mensajesPorSegmento()).filter(function (k) {
        return k !== 'Otro' && k.indexOf(PREFIJO_SITUACION) !== 0 && k.indexOf(PREFIJO_EVENTO) !== 0;
      })
    };
  }
  throw new Error('Acción desconocida: ' + accion);
}

/**
 * Las acciones guardadas sin conexión llegan con idUnico: si la app la
 * reenvía (porque no supo si llegó), no se repite.
 */
function ejecutarUnaVez(accion, d) {
  var id = String(d.idUnico || '');
  if (!/^[\w-]{8,64}$/.test(id)) return ejecutar(accion, d);
  var cache = CacheService.getScriptCache();
  var props = PropertiesService.getScriptProperties();
  var clave = 'hecho:' + id;
  if (cache.get(clave) || props.getProperty(clave)) return { repetido: true };
  var r = ejecutar(accion, d);
  cache.put(clave, '1', 21600);
  props.setProperty(clave, hoyISO());
  limpiarHechos(props);
  return r;
}

/** Borra las marcas de envíos de hace más de 15 días. */
function limpiarHechos(props) {
  if (Math.random() > 0.05) return;
  var limite = sumarDias(hoyISO(), -15);
  var todas = props.getProperties();
  Object.keys(todas).forEach(function (k) {
    if (k.indexOf('hecho:') === 0 && todas[k] < limite) props.deleteProperty(k);
  });
}

function conBloqueo(fn) {
  var lock = LockService.getScriptLock();
  lock.waitLock(20000);
  try { return fn(); } finally { lock.releaseLock(); }
}

function accionHoy() {
  asegurarDiaPreparado();
  asegurarMensajesSituacion();
  var hoy = hoyISO();
  var contactos = contactosRapidos();
  var mensajes = mensajesPorSegmento();
  // Primero quienes ya contestaron antes a esta hora (±1 h).
  var registros = leerRegistros(sumarDias(hoy, -89));
  var horas = horasQueContesta(registros);
  var ahora = parseInt(horaActual().split(':')[0], 10);
  var bloque = contactos.filter(function (c) { return c.bloque === hoy && !c.descartado; })
    .sort(function (a, b) {
      var ah = contactadoDesde(a, hoy) ? 1 : 0;
      var bh = contactadoDesde(b, hoy) ? 1 : 0;
      var ac = contestaCerca(horas[a.sno], ahora) ? 0 : 1;
      var bc = contestaCerca(horas[b.sno], ahora) ? 0 : 1;
      return ah - bh || ac - bc || compararCandidatos(a, b);
    });
  var seguimientos = contactos.filter(function (c) {
    return c.proximoSeguimiento && c.proximoSeguimiento <= hoy && !c.numeroEquivocado &&
      ['Inscrito', 'No interesado'].indexOf(c.estado) < 0;
  }).sort(function (a, b) {
    return a.proximoSeguimiento < b.proximoSeguimiento ? -1 : a.proximoSeguimiento > b.proximoSeguimiento ? 1 : 0;
  }).slice(0, 150);
  var citas = contactos.filter(function (c) {
    return c.cita && c.cita.slice(0, 10) >= hoy && c.estado === 'Agendado';
  }).sort(function (a, b) { return a.cita < b.cita ? -1 : 1; }).slice(0, 30);
  var s = estadisticasDelDia(registros, contactos, hoy);
  delete s.entradas;
  var confirmadas = citasConfirmadas();
  var avisos = avisosDeClientes(hoy, contactos, leerVentas());
  var conHora = function (c) {
    var x = paraApp(c, mensajes);
    if (contestaCerca(horas[c.sno], ahora)) x.contestaAEstaHora = true;
    return x;
  };
  return {
    hoy: hoy,
    tamanoBloque: tamanoBloque(),
    bloque: bloque.map(conHora),
    seguimientos: seguimientos.map(conHora),
    citas: citas.map(function (c) {
      var o = paraApp(c, mensajes);
      if (confirmadas[c.sno] === c.cita) o.citaConfirmada = true;
      return o;
    }),
    mensajeConfirmarCita: String(leerConfig()['Mensaje para confirmar cita'] || ''),
    recompras: recomprasHoy(hoy, contactos),
    acciones: accionesDeHoy(hoy, contactos),
    postVenta: avisos.postVenta,
    pedirReferidos: avisos.pedirReferidos,
    inventarioBajo: inventarioBajo(),
    sociosQuietos: accionSociosQuietosCuenta(),
    mensajesSituacion: mensajesPorSituacion(mensajes),
    mejorHorario: horario(registros).mejor,
    cumpleanos: proximosCumples(contactos, hoy, 7).slice(0, 30).map(function (x) {
      var o = paraApp(x.c, mensajes);
      o.diasCumple = x.dias;
      return o;
    }),
    rescatar: interesadosOlvidados(contactos, hoy, DIAS_RESCATE).length,
    segundaOportunidad: segundaOportunidad(contactos, hoy, DIAS_SEGUNDA_OPORTUNIDAD).length,
    videos: videosDesdeAyer(hoy),
    seguimientosSocios: seguimientosSociosHoy(hoy),
    arranque: arranquePendiente(hoy),
    estadisticas: s
  };
}

/**
 * Busca por páginas. Con conTotal devuelve {contactos, total}; sin él, la
 * lista sola (así responde a las versiones anteriores de la app).
 */
function accionBuscar(q, limite, desde, conTotal) {
  var mensajes = mensajesPorSegmento();
  var todos = coincidencias(contactosRapidos(), q);
  var inicio = Math.max(Number(desde) || 0, 0);
  var pagina = todos.slice(inicio, inicio + Math.min(Number(limite) || 50, 200))
    .map(function (c) { return paraApp(c, mensajes); });
  return conTotal ? { contactos: pagina, total: todos.length } : pagina;
}

function accionContacto(sno, fila) {
  var c = buscarContacto(sno, fila);
  if (!c) throw new Error('No se encontró el contacto');
  var historial = leerRegistros().filter(function (r) { return r.sno === String(sno); }).reverse();
  var o = paraApp(c, mensajesPorSegmento());
  var t = temperatura(c, hoyISO(), videosVistos()[c.sno]);
  if (t !== null) o.temperatura = t;
  return { contacto: o, historial: historial };
}

function accionRegistrar(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  var hoy = hoyISO();
  var fecha = fechaOriginal(d.fechaOriginal, hoy);
  var hora = fecha !== hoy || /^\d{2}:\d{2}$/.test(String(d.horaOriginal || ''))
    ? String(d.horaOriginal || '') : horaActual();
  var r = aplicarAccion(c, {
    canal: d.canal, resultado: d.resultado, estado: d.estado, nota: d.nota,
    proximaFecha: d.proximaFecha, proximoPaso: d.proximoPaso
  }, fecha, hora || horaActual());
  avanzarSecuencia(c, r.cambios, d.resultado, fecha, !!(d.proximaFecha || d.proximoPaso));
  if (r.cambios.secuencia !== undefined) asegurarColumna('secuencia', '#fff2cc');
  if (r.cambios.proximoPaso !== r.registro.proximoPaso) {
    r.registro.proximoPaso = r.cambios.proximoPaso;
    r.registro.proximaFecha = r.cambios.proximoSeguimiento;
  }
  agregarCalificacionAuto(c, r.cambios, calificacionAuto(c, r.cambios.estado,
    r.cambios.noContesto || c.noContesto, d.resultado));
  escribirCambios(c.fila, r.cambios);
  if (r.cambios.estado === 'Inscrito' && c.estado !== 'Inscrito') iniciarArranqueSiFalta(c, fecha);
  var g = r.registro;
  libro().getSheetByName(HOJA_REGISTRO).appendRow([aFechaHoja(g.fecha), g.hora, g.sno,
    g.nombre, g.telefono, g.canal, g.resultado, g.estado, g.nota, g.proximoPaso,
    aFechaHoja(g.proximaFecha)]);
  var actualizado = conCambios(c, r.cambios);
  actualizarCache(actualizado);
  return { contacto: paraApp(actualizado, mensajesPorSegmento()), registro: g };
}

function accionAgregar(d) {
  var nombre = String(d.nombre || '').trim();
  if (!nombre) throw new Error('Falta el nombre');
  var h = hojaContactos();
  // Solo se leen nombre y teléfono (E:F) y SNo (O), no las filas completas.
  var total = Math.max(h.getLastRow() - 1, 0);
  var nombresTel = total ? h.getRange(2, COL.nombre, total, 2).getValues() : [];
  var snos = total ? h.getRange(2, COL.sno, total, 1).getValues() : [];
  var telefono = formatearTelefono(d.telefono);
  var digitos = telefono.replace(/\D/g, '');
  if (digitos.length >= 7 && !d.forzar) {
    for (var i = 0; i < nombresTel.length; i++) {
      var tel = String(nombresTel[i][1]);
      if (tel && tel.replace(/\D/g, '').slice(-10) === digitos.slice(-10)) {
        throw new Error('Ya existe: ' + String(nombresTel[i][0]).trim() + ' (' + tel + ')');
      }
    }
  }
  var maxSno = snos.reduce(function (m, r) { return Math.max(m, Number(r[0]) || 0); }, 0);
  var sno = String(maxSno + 1);
  var hoy = hoyISO();
  // Calificación (B) y Acción (P) opcionales; con Acción se llena la Fecha (Q).
  var calificacion = ['A', 'B', 'C', 'D'].indexOf(d.calificacion) >= 0 ? d.calificacion : '';
  var accion = d.marca === 'Llamada' || d.marca === 'WhatsApp' ? d.marca : '';
  // A..U (sin tocar la V, que es una fórmula), luego W..AE.
  h.appendRow(['', calificacion, '', String(d.segmento || 'Nuevo (por clasificar)'), nombre, telefono,
    '', 'Colombia', String(d.ciudad || ''), '', '', 'agregado desde la app',
    'Calificar y contactar', digitos.length >= 7 ? 'https://wa.me/' + digitos : '', sno,
    accion, accion ? aFechaHoja(hoy) : '', 'Pendiente', '', '', String(d.notas || '')]);
  var fila = h.getLastRow();
  var extra = { bloque: d.alBloqueDeHoy ? hoy : '', proximoPaso: 'Primer contacto' };
  if (d.referidoPor) {
    asegurarColumna('referidoPor', '#d9ead3');
    extra.referidoPor = String(d.referidoPor);
  }
  escribirCambios(fila, extra);
  olvidarCache();
  var nuevo = conCambios({
    fila: fila, prioridad: '', calificacion: calificacion, segmento: String(d.segmento || 'Nuevo (por clasificar)'),
    nombre: nombre, telefono: telefono, ciudad: String(d.ciudad || ''), linkWa: '', sno: sno,
    accion: accion, fechaAccion: accion ? hoy : '', estado: 'Pendiente', ultimoContacto: '', proximoSeguimiento: '',
    notas: String(d.notas || ''), bloque: '', ultimoCanal: '', llamadas: 0, whatsapps: 0,
    noContesto: 0, fechasSinRespuesta: '', fechaContesto: '', numeroEquivocado: false, proximoPaso: ''
  }, extra);
  return { contacto: paraApp(nuevo, mensajesPorSegmento()) };
}

/**
 * Contactos sin calificar (sin Acción en la columna P) que siguen por
 * contactar, por prioridad. Calificar = marcar Llamada o WhatsApp, como al
 * editar la columna P a mano (el onEdit de la hoja llena la Fecha).
 */
function accionPorCalificar(desde, limite) {
  // Señales y siguiente acción sugerida (L:M): dos columnas, una lectura.
  var h = hojaContactos();
  var extra = h.getLastRow() >= 2
    ? h.getRange(2, COL.senales, h.getLastRow() - 1, 2).getValues() : [];
  var lista = porCalificar(contactosRapidos(), function (c) {
    return (extra[c.fila - 2] || [''])[0];
  });
  var inicio = Math.max(Number(desde) || 0, 0);
  var pagina = lista.slice(inicio, inicio + Math.min(Number(limite) || 30, 100));
  var mensajes = mensajesPorSegmento();
  return {
    total: lista.length,
    contactos: pagina.map(function (c) {
      var o = paraApp(c, mensajes);
      var fila = extra[c.fila - 2] || ['', ''];
      o.senales = String(fila[0]).slice(0, 300);
      o.siguienteAccion = String(fila[1]).slice(0, 200);
      return o;
    })
  };
}

function accionCalificar(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  var r = calificar(c, d, hoyISO());
  if (r.cambios.calificacion !== undefined &&
      hojaContactos().getRange(c.fila, COL.calificacion).getFormula()) {
    delete r.cambios.calificacion; // la calificación es una fórmula: no se toca
  }
  escribirCambios(c.fila, r.cambios);
  var actualizado = conCambios(c, r.cambios);
  actualizarCache(actualizado);
  // Lo que había antes, para que la app pueda deshacer.
  var antes = {};
  Object.keys(r.cambios).forEach(function (k) { antes[k] = c[k] === undefined ? '' : c[k]; });
  return { contacto: paraApp(actualizado, mensajesPorSegmento()), antes: antes };
}

/** Deshace una calificación: devuelve P, Q, B y el bloque a como estaban. */
function accionDeshacerCalificacion(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  var cambios = valoresParaDeshacer(d.antes);
  if (cambios.calificacion !== undefined &&
      hojaContactos().getRange(c.fila, COL.calificacion).getFormula()) {
    delete cambios.calificacion;
  }
  escribirCambios(c.fila, cambios);
  var actualizado = conCambios(c, cambios);
  actualizarCache(actualizado);
  return { contacto: paraApp(actualizado, mensajesPorSegmento()) };
}

/** Asegura la columna AF y la pestaña Descartados (hojas ya configuradas). */
function prepararDescartados() {
  asegurarColumna('descartado', '#f4cccc');
  return crearHoja(HOJA_DESCARTADOS, ENCABEZADO_DESCARTADOS, '#f4cccc');
}

/** Agrega una columna nueva (AF en adelante) con su encabezado si falta. */
function asegurarColumna(campo, color) {
  var h = hojaContactos();
  if (h.getMaxColumns() < COL[campo]) {
    h.insertColumnsAfter(h.getMaxColumns(), COL[campo] - h.getMaxColumns());
  }
  var celda = h.getRange(1, COL[campo]);
  if (!celda.getValue()) {
    celda.setValue(NUEVAS_COLUMNAS[COL[campo] - COL.bloque])
      .setFontWeight('bold').setBackground(color);
  }
}

/** Agenda una cita: la guarda en la hoja y la crea en Google Calendar. */
function accionAgendar(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  var cambios = agendar(c, d.fecha, d.hora, hoyISO());
  asegurarColumna('cita', '#d9d2e9');
  escribirCambios(c.fila, cambios);
  var actualizado = conCambios(c, cambios);
  actualizarCache(actualizado);
  var calendario = false;
  var errorCalendario = '';
  try {
    var inicio = Utilities.parseDate(cambios.cita, zona(), 'yyyy-MM-dd HH:mm');
    var minutos = Math.min(Math.max(Number(d.minutos) || 60, 15), 240);
    var fin = new Date(inicio.getTime() + minutos * 60000);
    var evento = CalendarApp.getDefaultCalendar().createEvent('Cita: ' + c.nombre, inicio, fin, {
      description: 'Teléfono: ' + c.telefono + '\nSegmento: ' + c.segmento +
        (c.ciudad ? '\nCiudad: ' + c.ciudad : '') +
        (d.nota ? '\n\n' + String(d.nota).slice(0, 500) : '') +
        (c.notas ? '\n\nNotas:\n' + c.notas.slice(-800) : '') + '\n\n(Agendada desde Mi Red)'
    });
    evento.addPopupReminder(60);
    calendario = true;
  } catch (e) {
    errorCalendario = String(e && e.message ? e.message : e);
  }
  return {
    contacto: paraApp(actualizado, mensajesPorSegmento()),
    calendario: calendario, errorCalendario: errorCalendario
  };
}

/** Sugerencia de Gemini para calificar (sin enviar teléfonos). */
function accionSugerirCalificacion(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  if (!PropertiesService.getScriptProperties().getProperty('GEMINI_API_KEY')) {
    throw new Error('Falta la clave de Gemini: en la hoja usa Mi Red App → 2. Guardar clave de Gemini.');
  }
  var lm = hojaContactos().getRange(c.fila, COL.senales, 1, 2).getValues()[0];
  var texto = llamarGemini(promptCalificar(c, lm[0], lm[1]), { temperature: 0.3, json: true });
  if (!texto) throw new Error(mensajeGemini());
  return leerSugerencia(texto);
}

/** Metas, racha, embudo, conversión y horario. */
function accionAvance() {
  var hoy = hoyISO();
  var registros = leerRegistros(sumarDias(hoy, -89));
  return {
    hoy: hoy,
    embudo: embudo(contactosRapidos()),
    conversion: conversion(registros),
    horario: horario(registros),
    dias: porDia(registros, hoy, 60)
  };
}

/** "No agregar": lo marca como descartado y lo copia a la pestaña Descartados. */
function accionDescartar(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  var hoja = prepararDescartados();
  escribirCambios(c.fila, { descartado: 'Sí' });
  hoja.appendRow([aFechaHoja(hoyISO()), c.sno, c.nombre, c.telefono, c.segmento,
    c.ciudad, c.calificacion, c.fila]);
  var actualizado = conCambios(c, { descartado: true });
  actualizarCache(actualizado);
  return { contacto: paraApp(actualizado, mensajesPorSegmento()) };
}

function accionNoInteresado(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  var cambios = marcarNoInteresado(c, hoyISO());
  cambios.secuencia = c.secuencia ? '' : undefined;
  if (cambios.secuencia === undefined) delete cambios.secuencia;
  agregarCalificacionAuto(c, cambios, c.calificacion !== 'D' ? 'D' : '');
  escribirCambios(c.fila, cambios);
  var actualizado = conCambios(c, cambios);
  actualizarCache(actualizado);
  return { contacto: paraApp(actualizado, mensajesPorSegmento()) };
}

var HOJA_BORRADOS = 'Borrados';

/**
 * Borra un contacto de "Contactos calificados". Antes copia la fila completa
 * (con la fecha) a la pestaña Borrados, para poder recuperarla.
 */
function accionBorrar(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  borrarFila(c);
  olvidarCache(); // las filas de abajo cambiaron de número
  return { borrado: c.sno };
}

/** Copia la fila a Borrados y la quita de la hoja (cuida la fórmula de V2). */
function borrarFila(c) {
  var h = hojaContactos();
  var columnas = columnasALeer(h);
  var borrados = libro().getSheetByName(HOJA_BORRADOS);
  if (!borrados) {
    var encabezado = h.getRange(1, 1, 1, columnas).getValues()[0];
    borrados = crearHoja(HOJA_BORRADOS, ['Fecha borrado'].concat(encabezado), '#d9d9d9');
  }
  var fila = h.getRange(c.fila, 1, 1, columnas).getValues()[0];
  borrados.appendRow([aFechaHoja(hoyISO())].concat(fila.map(function (v, i) {
    return i === COL.nivel - 1 ? '' : v; // el nivel es una fórmula: no se copia
  })));
  // La fórmula del nivel (ARRAYFORMULA) vive en V2: si se borra la fila 2,
  // se vuelve a poner en la nueva fila 2.
  var formulaNivel = c.fila === 2 ? h.getRange(2, COL.nivel).getFormula() : '';
  h.deleteRow(c.fila);
  if (formulaNivel && h.getLastRow() >= 2) h.getRange(2, COL.nivel).setFormula(formulaNivel);
}

/** Deshace "No agregar": borra la marca y su fila en Descartados. */
function accionRestaurar(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  var hoja = prepararDescartados();
  escribirCambios(c.fila, { descartado: '' });
  if (hoja.getLastRow() >= 2) {
    var snos = hoja.getRange(2, 2, hoja.getLastRow() - 1, 1).getValues();
    for (var i = snos.length - 1; i >= 0; i--) {
      if (String(snos[i][0]) === String(c.sno)) { hoja.deleteRow(i + 2); break; }
    }
  }
  var actualizado = conCambios(c, { descartado: false });
  actualizarCache(actualizado);
  return { contacto: paraApp(actualizado, mensajesPorSegmento()) };
}

function accionSegundaOportunidad() {
  var mensajes = mensajesPorSegmento();
  return segundaOportunidad(contactosRapidos(), hoyISO(), DIAS_SEGUNDA_OPORTUNIDAD).slice(0, 150).map(function (x) {
    var o = paraApp(x.c, mensajes);
    o.diasSinContacto = x.dias;
    return o;
  });
}

/** {sno: 'aaaa-mm-dd'} de la última vez que cada uno abrió un video. */
function videosVistos() {
  var h = libro().getSheetByName(HOJA_VIDEOS);
  var mapa = {};
  if (!h || h.getLastRow() < 2) return mapa;
  h.getRange(2, 1, h.getLastRow() - 1, ENCABEZADO_VIDEOS.length).getValues().forEach(function (r) {
    var f = aISO(r[7]);
    if (f && (!mapa[String(r[1])] || f > mapa[String(r[1])])) mapa[String(r[1])] = f;
  });
  return mapa;
}

function accionTermometro() {
  var hoy = hoyISO();
  var vistos = videosVistos();
  var mensajes = mensajesPorSegmento();
  var cuenta = { caliente: 0, tibio: 0, 'frío': 0 };
  var lista = [];
  contactosRapidos().forEach(function (c) {
    var t = temperatura(c, hoy, vistos[c.sno]);
    if (t === null || !ultimoToque(c)) return;
    cuenta[nivelTemperatura(t)]++;
    if (t > 0) lista.push({ c: c, t: t });
  });
  lista.sort(function (a, b) { return b.t - a.t; });
  return {
    cuenta: cuenta,
    contactos: lista.slice(0, 40).map(function (x) {
      var o = paraApp(x.c, mensajes);
      o.temperatura = x.t;
      return o;
    })
  };
}

function hojaVideos() { return crearHoja(HOJA_VIDEOS, ENCABEZADO_VIDEOS, '#f4cccc'); }

/** Crea un enlace de video con seguimiento para un contacto. La app arma la dirección (?v=código). */
function accionEnlaceVideo(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  var url = String(d.url || '').trim();
  if (!/^https:\/\/\S+$/.test(url)) throw new Error('Pega el enlace del video (empieza por https://)');
  var codigo = Utilities.getUuid().replace(/-/g, '').slice(0, 14);
  hojaVideos().appendRow([codigo, c.sno, c.nombre, url, new Date(), '', 0, '']);
  if (d.guardar) accionGuardarAjuste({ nombre: 'Enlace del video de presentación', valor: url });
  var linea = ddmm(hoyISO()) + ' le envié el video';
  guardarEnContacto(c, { notas: c.notas ? c.notas + '\n' + linea : linea });
  return { codigo: codigo };
}

/** Lo que abre la persona (sin token). */
function paginaVideo(codigo) {
  var fila = buscarVideo(codigo);
  if (!fila) {
    return HtmlService.createHtmlOutput('<p style="font-family:Arial;text-align:center;padding:40px">Este enlace ya no está disponible.</p>');
  }
  return HtmlService.createHtmlOutput(htmlVideo(primerNombre(String(fila.valores[2])), String(fila.valores[3]), codigo))
    .setTitle('Video de la presentación')
    .addMetaTag('viewport', 'width=device-width, initial-scale=1');
}

function buscarVideo(codigo) {
  var h = libro().getSheetByName(HOJA_VIDEOS);
  if (!h || h.getLastRow() < 2 || !/^[0-9a-f]{8,20}$/.test(codigo)) return null;
  var valores = h.getRange(2, 1, h.getLastRow() - 1, ENCABEZADO_VIDEOS.length).getValues();
  for (var i = 0; i < valores.length; i++) {
    if (String(valores[i][0]) === codigo) return { hoja: h, fila: i + 2, valores: valores[i] };
  }
  return null;
}

/** Lo llama la página del video desde el navegador de la persona. */
function registrarVideo(codigo) {
  return conBloqueo(function () {
    var v = buscarVideo(String(codigo || ''));
    if (!v) return false;
    var ahora = new Date();
    var primera = v.valores[5] === '' || v.valores[5] === null;
    v.hoja.getRange(v.fila, 6, 1, 3).setValues([[primera ? ahora : v.valores[5], (Number(v.valores[6]) || 0) + 1, ahora]]);
    if (primera) {
      var c = buscarContacto(String(v.valores[1]));
      if (c) {
        var linea = ddmm(hoyISO()) + ' ' + horaActual() + ' abrió el video 🎬';
        guardarEnContacto(c, {
          notas: c.notas ? c.notas + '\n' + linea : linea,
          proximoSeguimiento: hoyISO(),
          proximoPaso: 'Vio el video: llámalo hoy'
        });
      }
    }
    return true;
  });
}

/** Resumen de los videos enviados (los más recientes primero). */
function accionVideos() {
  var h = libro().getSheetByName(HOJA_VIDEOS);
  var enlace = String(leerConfig()['Enlace del video de presentación'] || '');
  if (!h || h.getLastRow() < 2) return { recientes: [], enviados: 0, abiertos: 0, enlace: enlace };
  var filas = h.getRange(2, 1, h.getLastRow() - 1, ENCABEZADO_VIDEOS.length).getValues();
  return {
    enlace: enlace,
    enviados: filas.length,
    abiertos: filas.filter(function (r) { return r[5] !== ''; }).length,
    recientes: filas.slice(-100).reverse().map(function (r) {
      return { sno: String(r[1]), nombre: String(r[2]), enviado: aFechaHora(r[4]),
        abierto: aFechaHora(r[5]), veces: Number(r[6]) || 0, ultima: aFechaHora(r[7]) };
    })
  };
}

/** Quiénes abrieron un video desde ayer (para Hoy). */
function videosDesdeAyer(hoy) {
  var h = libro().getSheetByName(HOJA_VIDEOS);
  if (!h || h.getLastRow() < 2) return [];
  var ayer = sumarDias(hoy, -1);
  var vistos = {};
  h.getRange(2, 1, h.getLastRow() - 1, ENCABEZADO_VIDEOS.length).getValues().forEach(function (r) {
    var u = aFechaHora(r[7]);
    if (u && u.slice(0, 10) >= ayer) vistos[String(r[1])] = { sno: String(r[1]), nombre: String(r[2]), cuando: u, veces: Number(r[6]) || 0 };
  });
  return Object.keys(vistos).map(function (k) { return vistos[k]; })
    .sort(function (a, b) { return a.cuando < b.cuando ? 1 : -1; });
}

function accionPreguntar(d) {
  var pregunta = String(d.pregunta || '').trim();
  if (!pregunta) throw new Error('Escribe tu pregunta');
  if (!PropertiesService.getScriptProperties().getProperty('GEMINI_API_KEY')) {
    throw new Error('Falta la clave de Gemini: en la hoja usa Mi Red App → 2. Guardar clave de Gemini.');
  }
  var hoy = hoyISO();
  var contactos = contactosRapidos();
  var segmentos = {};
  contactos.forEach(function (c) { if (c.segmento) segmentos[c.segmento] = true; });
  var texto = llamarGemini(promptPregunta(pregunta, hoy, Object.keys(segmentos)), { temperature: 0, json: true });
  if (!texto) throw new Error(mensajeGemini());
  var filtro;
  try {
    filtro = JSON.parse(String(texto).replace(/^```(json)?/i, '').replace(/```\s*$/, '').trim());
  } catch (e) { throw new Error('No entendí la pregunta. Prueba con otras palabras.'); }
  if (!filtro || typeof filtro !== 'object') throw new Error('No entendí la pregunta. Prueba con otras palabras.');
  var registros = filtro.fuente === 'registros' ? leerRegistros(/^\d{4}-\d{2}-\d{2}$/.test(String(filtro.desde || '')) ? filtro.desde : '') : [];
  var r = aplicarPregunta(contactos, registros, filtro, hoy);
  var mensajes = mensajesPorSegmento();
  return {
    explicacion: String(filtro.explicacion || '').slice(0, 200),
    fuente: r.fuente, total: r.total, registros: r.registros,
    contactos: r.contactos.slice(0, 60).map(function (c) { return paraApp(c, mensajes); })
  };
}

/** Pestaña "Tablero" con tablas y gráficos (se rehace cada vez). */
function actualizarTablero() {
  var hoy = hoyISO();
  var h = libro().getSheetByName(HOJA_TABLERO) || libro().insertSheet(HOJA_TABLERO);
  h.getCharts().forEach(function (g) { h.removeChart(g); });
  h.clear();
  var registros = leerRegistros(sumarDias(hoy, -89));
  var ventas = leerVentas();
  var mes = hoy.slice(0, 7);
  var tablas = [
    { col: 1, titulo: 'Embudo', tipo: Charts.ChartType.BAR,
      filas: [['Etapa', 'Contactos']].concat(embudo(contactosRapidos()).etapas.map(function (e) { return [e.etapa, e.contactos]; })) },
    { col: 4, titulo: 'Contactos por semana', tipo: Charts.ChartType.COLUMN,
      filas: [['Semana', 'Contactos', 'Conversaciones']].concat(porSemana(registros, hoy, 12).map(function (s) {
        return ['Sem. ' + s.semana, s.contactos, s.conversaciones]; })) },
    { col: 8, titulo: 'Ingresos por mes', tipo: Charts.ChartType.COLUMN,
      filas: [['Mes', 'Ventas', 'Comisiones']].concat([5, 4, 3, 2, 1, 0].map(function (i) {
        var r = resumenVentas(ventas, mesAnterior(mes, i)); return ['Mes ' + r.mes, r.ventas, r.comisiones]; })) },
    { col: 12, titulo: 'Llamadas por hora (90 días)', tipo: Charts.ChartType.COLUMN,
      filas: [['Hora', 'Llamadas', 'Contestaron']].concat(horario(registros).porHora.slice(7, 22).map(function (x) {
        return [x.hora + ' h', x.llamadas, x.contestaron]; })) }
  ];
  h.getRange(1, 1).setValue('Tablero de Mi Red · actualizado ' + ddmm(hoy) + ' ' + horaActual() +
    ' (se actualiza solo cada mañana; no escribas aquí)').setFontWeight('bold');
  tablas.forEach(function (t, i) {
    h.getRange(3, t.col).setValue(t.titulo).setFontWeight('bold');
    var rango = h.getRange(4, t.col, t.filas.length, t.filas[0].length);
    rango.setValues(t.filas);
    h.getRange(4, t.col, 1, t.filas[0].length).setFontWeight('bold').setBackground('#fff2cc');
    h.insertChart(h.newChart().setChartType(t.tipo).addRange(rango)
      .setPosition(22 + Math.floor(i / 2) * 20, 1 + (i % 2) * 8, 0, 0)
      .setOption('title', t.titulo).setOption('legend', { position: 'bottom' }).build());
  });
  return { ok: true, actualizado: hoy + ' ' + horaActual() };
}

/** Correo con la semana; desdeApp = true lo envía aunque esté apagado. */
function enviarResumenSemanal(desdeApp) {
  if (desdeApp !== true && String(leerConfig()['Resumen semanal por correo (Sí/No)']).trim().toLowerCase() === 'no') return { enviado: false };
  var correo = Session.getEffectiveUser().getEmail();
  if (!correo) throw new Error('No se pudo saber tu correo');
  var hoy = hoyISO();
  var p = hoy.split('-');
  var dia = new Date(Date.UTC(+p[0], +p[1] - 1, +p[2])).getUTCDay();
  var lunes = sumarDias(hoy, -((dia + 6) % 7));
  var registros = leerRegistros(sumarDias(lunes, -7));
  var ventas = leerVentas();
  var contactos = contactosRapidos();
  var vistos = videosVistos();
  var calientes = contactos.map(function (c) { return { c: c, t: temperatura(c, hoy, vistos[c.sno]) }; })
    .filter(function (x) { return x.t !== null && x.t >= 60; })
    .sort(function (a, b) { return b.t - a.t; }).slice(0, 5)
    .map(function (x) { return x.c.nombre; });
  var m = correoResumenSemanal({
    semana: numerosPeriodo(registros, ventas, contactos, lunes, hoy),
    anterior: numerosPeriodo(registros, ventas, contactos, sumarDias(lunes, -7), sumarDias(lunes, -1)),
    rescatar: interesadosOlvidados(contactos, hoy, DIAS_RESCATE).length,
    segunda: segundaOportunidad(contactos, hoy, DIAS_SEGUNDA_OPORTUNIDAD).length,
    arranque: arranquePendiente(hoy),
    cumples: proximosCumples(contactos, hoy, 7).slice(0, 10).map(function (x) { return { nombre: x.c.nombre, dias: x.dias }; }),
    calientes: calientes,
    enlace: libro().getUrl()
  });
  MailApp.sendEmail({ to: correo, subject: m.asunto, body: m.texto, htmlBody: m.html, name: 'Mi Red' });
  return { enviado: true, correo: correo };
}

function resumenSemanalDesdeMenu() {
  var r = enviarResumenSemanal(true);
  SpreadsheetApp.getUi().alert('Resumen enviado a ' + r.correo);
}

function tableroDesdeMenu() {
  actualizarTablero();
  libro().setActiveSheet(libro().getSheetByName(HOJA_TABLERO));
}

function accionRescatar() {
  var mensajes = mensajesPorSegmento();
  return interesadosOlvidados(contactosRapidos(), hoyISO(), DIAS_RESCATE).slice(0, 150).map(function (x) {
    var o = paraApp(x.c, mensajes);
    o.diasSinContacto = x.dias;
    return o;
  });
}

/** Idea para el estado de WhatsApp: una por día (se guarda); "otra" pide una nueva. */
function accionIdeaEstado(d) {
  var props = PropertiesService.getScriptProperties();
  if (!props.getProperty('GEMINI_API_KEY')) {
    throw new Error('Falta la clave de Gemini: en la hoja usa Mi Red App → 2. Guardar clave de Gemini.');
  }
  var hoy = hoyISO();
  var guardada = null;
  try { guardada = JSON.parse(props.getProperty('IDEA_ESTADO') || 'null'); } catch (e) { guardada = null; }
  if (guardada && guardada.fecha === hoy && !d.otra) return guardada;
  var salto = guardada && guardada.fecha === hoy ? (guardada.salto || 0) + 1 : 0;
  var tema = temaDelDia(hoy, salto);
  var texto = llamarGemini(promptEstado(tema), { temperature: 0.9 });
  if (!texto) throw new Error(mensajeGemini());
  var idea = { fecha: hoy, tema: tema, texto: texto.replace(/\*\*/g, '').replace(/^"|"$/g, '').trim(), salto: salto };
  props.setProperty('IDEA_ESTADO', JSON.stringify(idea));
  return idea;
}

function hojaArranque() {
  return crearHoja(HOJA_ARRANQUE, ['SNo', 'Nombre', 'Inicio'].concat(PASOS_ARRANQUE.map(function (p) { return p[1]; })), '#d0e0e3');
}

function leerArranque(h) {
  if (h.getLastRow() < 2) return [];
  return h.getRange(2, 1, h.getLastRow() - 1, 3 + PASOS_ARRANQUE.length).getValues().map(function (r, i) {
    return { fila: i + 2, sno: String(r[0]), nombre: String(r[1]), inicio: aISO(r[2]),
      hechos: r.slice(3).map(function (x) { return aISO(x); }) };
  }).filter(function (x) { return x.inicio; });
}

/** Empieza el plan de arranque de un inscrito (si no lo tiene ya). */
function iniciarArranqueSiFalta(c, fecha) {
  var h = hojaArranque();
  var existe = leerArranque(h).some(function (x) { return x.sno === String(c.sno); });
  if (!existe) {
    h.appendRow([String(c.sno), c.nombre, aFechaHoja(fecha)].concat(PASOS_ARRANQUE.map(function () { return ''; })));
  }
  return !existe;
}

function accionArranque() {
  var hoy = hoyISO();
  return leerArranque(hojaArranque()).map(function (x) { return estadoArranque(x, hoy); })
    .sort(function (a, b) {
      var ca = a.siguiente ? 0 : 1; var cb = b.siguiente ? 0 : 1;
      return ca - cb || (b.siguiente ? b.siguiente.atraso : 0) - (a.siguiente ? a.siguiente.atraso : 0) ||
        (a.inicio < b.inicio ? 1 : -1);
    });
}

/** Pasos de arranque que ya tocan (para Hoy). Sin pestaña, nada. */
function arranquePendiente(hoy) {
  var h = libro().getSheetByName(HOJA_ARRANQUE);
  if (!h) return [];
  return leerArranque(h).map(function (x) { return estadoArranque(x, hoy); })
    .filter(function (x) { return x.vencido; })
    .map(function (x) { return { sno: x.sno, nombre: x.nombre, paso: x.siguiente.nombre, atraso: x.siguiente.atraso }; });
}

function accionIniciarArranque(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  var nuevo = iniciarArranqueSiFalta(c, hoyISO());
  if (c.estado !== 'Inscrito') {
    var cambios = { estado: 'Inscrito', proximoPaso: 'Acompañar el arranque', proximoSeguimiento: hoyISO() };
    if (c.secuencia) cambios.secuencia = '';
    guardarEnContacto(c, cambios);
  }
  return { nuevo: nuevo, plan: accionArranque() };
}

function accionMarcarArranque(d) {
  var paso = Number(d.paso);
  if (!(paso >= 0 && paso < PASOS_ARRANQUE.length)) throw new Error('Paso no válido');
  var h = hojaArranque();
  var x = leerArranque(h).filter(function (y) { return y.sno === String(d.sno); })[0];
  if (!x) throw new Error('Esa persona no tiene plan de arranque');
  h.getRange(x.fila, 4 + paso).setValue(d.hecho ? aFechaHoja(hoyISO()) : '');
  return accionArranque();
}

function accionReporteMes(d) {
  var hoy = hoyISO();
  var mes = /^\d{4}-\d{2}$/.test(String(d.mes || '')) ? d.mes : hoy.slice(0, 7);
  var antes = mesAnterior(mes, 1);
  var registros = leerRegistros(antes + '-01');
  var ventas = leerVentas();
  var contactos = contactosRapidos();
  var fin = finDeMes(mes) < hoy ? finDeMes(mes) : hoy;
  return {
    mes: mes, hoja: libro().getName(),
    actual: numerosPeriodo(registros, ventas, contactos, mes + '-01', fin),
    anterior: numerosPeriodo(registros, ventas, contactos, antes + '-01', finDeMes(antes))
  };
}

function accionLogros() {
  var hoy = hoyISO();
  var registros = leerRegistros();
  var ventas = leerVentas();
  var contactos = contactosRapidos();
  // Semana desde el lunes.
  var p = hoy.split('-');
  var dia = new Date(Date.UTC(+p[0], +p[1] - 1, +p[2])).getUTCDay();
  var lunes = sumarDias(hoy, -((dia + 6) % 7));
  return {
    hoy: hoy,
    total: numerosPeriodo(registros, ventas, contactos, '2000-01-01', hoy),
    semana: numerosPeriodo(registros, ventas, contactos, lunes, hoy),
    mes: numerosPeriodo(registros, ventas, contactos, hoy.slice(0, 7) + '-01', hoy),
    dias: porDia(registros, hoy, 120)
  };
}

/** Contactos del celular (hasta 500 por envío), sin repetir números. */
function accionImportar(d) {
  var lista = (d.contactos || []).slice(0, 500);
  var h = hojaContactos();
  var total = Math.max(h.getLastRow() - 1, 0);
  var existentes = {};
  var maxSno = 0;
  if (total) {
    h.getRange(2, COL.telefono, total, 1).getValues().forEach(function (r) {
      var k = String(r[0]).replace(/\D/g, '').slice(-10);
      if (k.length >= 7) existentes[k] = true;
    });
    h.getRange(2, COL.sno, total, 1).getValues().forEach(function (r) {
      maxSno = Math.max(maxSno, Number(r[0]) || 0);
    });
  }
  var r = filasImportadas(lista, existentes, maxSno + 1, hoyISO());
  if (r.filas.length) {
    // A..U (la V puede tener la fórmula del nivel).
    h.getRange(h.getLastRow() + 1, 1, r.filas.length, r.filas[0].length).setValues(r.filas);
    olvidarCache();
  }
  return { agregados: r.filas.length, repetidos: r.repetidos, sinNumero: r.sinNumero };
}

/** Agrega la calificación automática a los cambios (si está activa y B no es fórmula). */
function agregarCalificacionAuto(c, cambios, nueva) {
  if (!nueva) return;
  if (String(leerConfig()['Calificación automática (Sí/No)']).trim().toLowerCase() === 'no') return;
  if (hojaContactos().getRange(c.fila, COL.calificacion).getFormula()) return;
  cambios.calificacion = nueva;
  if (cambios.notas) cambios.notas += ' · Calificación ' + (c.calificacion || '—') + '→' + nueva;
}

/** Cambia un contacto con un pequeño grupo de cambios y lo devuelve para la app. */
function guardarEnContacto(c, cambios) {
  escribirCambios(c.fila, cambios);
  var actualizado = conCambios(c, cambios);
  actualizarCache(actualizado);
  return { contacto: paraApp(actualizado, mensajesPorSegmento()) };
}

function accionCumple(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  var cumple = normalizarCumple(d.cumple);
  if (d.cumple && !cumple) throw new Error('Fecha no válida: usa día/mes, por ejemplo 25/03');
  asegurarColumna('cumple', '#fce5cd');
  return guardarEnContacto(c, { cumple: cumple });
}

function accionEtiquetar(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  asegurarColumna('etiquetas', '#d9ead3');
  return guardarEnContacto(c, { etiquetas: normalizarEtiquetas(d.etiquetas) });
}

function accionIniciarSecuencia(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  asegurarColumna('secuencia', '#fff2cc');
  var hoy = hoyISO();
  return guardarEnContacto(c, iniciarSecuencia(c, fechaOriginal(d.fecha, hoy), hoy));
}

function accionResumenContacto(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  if (!PropertiesService.getScriptProperties().getProperty('GEMINI_API_KEY')) {
    throw new Error('Falta la clave de Gemini: en la hoja usa Mi Red App → 2. Guardar clave de Gemini.');
  }
  var historial = leerRegistros().filter(function (r) { return r.sno === c.sno; });
  var senales = hojaContactos().getRange(c.fila, COL.senales).getValue();
  var texto = llamarGemini(promptPersona(c, historial, senales), { temperature: 0.3 });
  if (!texto) throw new Error(mensajeGemini());
  return { texto: texto.replace(/\*\*/g, '').trim() };
}

// --- Ventas e ingresos ------------------------------------------------------------

function hojaVentas() { return crearHoja(HOJA_VENTAS, ENCABEZADO_VENTAS, '#d9ead3'); }

function leerVentas() {
  var h = hojaVentas();
  if (h.getLastRow() < 2) return [];
  return h.getRange(2, 1, h.getLastRow() - 1, ENCABEZADO_VENTAS.length).getValues()
    .map(function (r, i) {
      return {
        fila: i + 2, fecha: aISO(r[0]), tipo: String(r[1]), sno: String(r[2]), nombre: String(r[3]),
        producto: String(r[4]), valor: valorNumero(r[5]), notas: String(r[6])
      };
    }).filter(function (v) { return v.fecha; });
}

function accionVentas() {
  var ventas = leerVentas();
  var mes = hoyISO().slice(0, 7);
  var config = leerConfig();
  var meses = [];
  for (var i = 5; i >= 0; i--) meses.push(resumenVentas(ventas, mesAnterior(mes, i)));
  var desde = mesAnterior(mes, 1);
  return {
    mes: mes,
    resumen: resumenVentas(ventas, mes),
    meses: meses,
    meta: valorNumero(config['Meta de ingresos del mes']),
    rango: { nombre: String(config['Siguiente rango'] || ''), volumen: valorNumero(config['Volumen para el siguiente rango']) },
    recientes: ventas.filter(function (v) { return v.fecha.slice(0, 7) >= desde; })
      .sort(function (a, b) { return a.fecha < b.fecha ? 1 : a.fecha > b.fecha ? -1 : b.fila - a.fila; })
      .slice(0, 80)
  };
}

function accionRegistrarVenta(d) {
  var tipo = TIPOS_VENTA.indexOf(d.tipo) >= 0 ? d.tipo : '';
  if (!tipo) throw new Error('Elige Venta, Inscripción o Comisión');
  var valor = valorNumero(d.valor);
  if (valor < 0 || (tipo !== 'Inscripción' && !(valor > 0))) throw new Error('Escribe el valor');
  var hoy = hoyISO();
  var fecha = /^\d{4}-\d{2}-\d{2}$/.test(String(d.fecha || '')) && d.fecha <= hoy ? d.fecha : hoy;
  var c = d.sno ? buscarContacto(d.sno, d.fila) : null;
  var producto = String(d.producto || '').trim().slice(0, 120);
  hojaVentas().appendRow([aFechaHoja(fecha), tipo, c ? c.sno : '', c ? c.nombre : String(d.nombre || ''),
    producto, valor, String(d.notas || '').slice(0, 500)]);
  var contacto = null;
  if (c) {
    var linea = ddmm(hoy) + ' ' + tipo + (producto ? ': ' + producto : '') + (valor ? ' ($' + valor + ')' : '');
    var cambios = { notas: c.notas ? c.notas + '\n' + linea : linea };
    if (tipo === 'Inscripción') {
      cambios.estado = 'Inscrito';
      cambios.proximoPaso = 'Acompañar el arranque';
      cambios.proximoSeguimiento = sumarDias(hoy, 2);
      if (c.secuencia) cambios.secuencia = '';
      iniciarArranqueSiFalta(c, fecha);
    } else if (tipo === 'Venta') {
      var etiquetas = normalizarEtiquetas(etiquetasDe(c).concat(['cliente']));
      if (etiquetas !== c.etiquetas) {
        asegurarColumna('etiquetas', '#d9ead3');
        cambios.etiquetas = etiquetas;
      }
      cambios.proximoPaso = 'Preguntar cómo le fue con ' + (producto || 'el producto');
      cambios.proximoSeguimiento = sumarDias(hoy, 3);
    }
    contacto = guardarEnContacto(c, cambios).contacto;
  }
  var inventario = null;
  if (tipo === 'Venta' && producto) {
    try { inventario = descontarVenta(producto, d.unidades); } catch (e) { inventario = null; }
  }
  return { contacto: contacto, resumen: resumenVentas(leerVentas(), hoy.slice(0, 7)), inventario: inventario };
}

/** Cambia un ajuste de la pestaña "App Mi Red" (solo los permitidos). */
function accionGuardarAjuste(d) {
  var nombre = String(d.nombre || '');
  if (AJUSTES_DESDE_APP.indexOf(nombre) < 0) throw new Error('Ajuste no permitido');
  var h = crearHoja(HOJA_CONFIG, ['Ajuste', 'Valor'], '#fce5cd');
  var valor = typeof d.valor === 'number' ? d.valor : String(d.valor || '').slice(0, 100);
  var filas = h.getLastRow() >= 2 ? h.getRange(2, 1, h.getLastRow() - 1, 1).getValues() : [];
  for (var i = 0; i < filas.length; i++) {
    if (String(filas[i][0]) === nombre) {
      h.getRange(i + 2, 2).setValue(valor);
      _config = null;
      return { ok: true };
    }
  }
  h.appendRow([nombre, valor]);
  _config = null;
  return { ok: true };
}

// --- Catálogo -----------------------------------------------------------------------

function hojaCatalogo() { return crearHoja(HOJA_CATALOGO, ENCABEZADO_CATALOGO, '#fce5cd'); }

function accionCatalogo() {
  var h = hojaCatalogo();
  if (h.getLastRow() < 2) return [];
  return h.getRange(2, 1, h.getLastRow() - 1, ENCABEZADO_CATALOGO.length).getValues()
    .map(function (r, i) {
      return {
        fila: i + 2, producto: String(r[0]).trim(), precio: valorNumero(r[1]),
        beneficios: String(r[2]), foto: String(r[3]).trim(),
        activo: String(r[4]).trim().toLowerCase() !== 'no'
      };
    }).filter(function (p) { return p.producto; });
}

function accionGuardarProducto(d) {
  var producto = String(d.producto || '').trim().slice(0, 120);
  if (!producto) throw new Error('Falta el nombre del producto');
  var foto = String(d.foto || '').trim();
  if (foto && !/^https?:\/\//i.test(foto)) throw new Error('La foto debe ser un enlace que empiece por https://');
  var fila = [producto, valorNumero(d.precio), String(d.beneficios || '').slice(0, 1000), foto,
    d.activo === false ? 'No' : 'Sí'];
  var h = hojaCatalogo();
  var n = Number(d.fila);
  if (n >= 2 && n <= h.getLastRow()) h.getRange(n, 1, 1, fila.length).setValues([fila]);
  else h.appendRow(fila);
  return accionCatalogo();
}

// --- Copia de seguridad ------------------------------------------------------------

function carpetaCopias() {
  var props = PropertiesService.getScriptProperties();
  var id = props.getProperty('CARPETA_COPIAS');
  if (id) {
    try {
      var f = DriveApp.getFolderById(id);
      if (!f.isTrashed()) return f;
    } catch (e) { /* se creó de nuevo abajo */ }
  }
  var carpeta = DriveApp.createFolder(CARPETA_COPIAS);
  props.setProperty('CARPETA_COPIAS', carpeta.getId());
  return carpeta;
}

/** Copia completa de la hoja en Drive; guarda las últimas 8 (lo ejecuta un activador cada domingo). */
function copiaSeguridad() {
  var ss = libro();
  var hoy = hoyISO();
  var carpeta = carpetaCopias();
  var copia = DriveApp.getFileById(ss.getId()).makeCopy(ss.getName() + ' (copia ' + hoy + ')', carpeta);
  var archivos = [];
  var it = carpeta.getFiles();
  while (it.hasNext()) archivos.push(it.next());
  archivos.sort(function (a, b) { return b.getDateCreated().getTime() - a.getDateCreated().getTime(); });
  archivos.slice(COPIAS_A_GUARDAR).forEach(function (f) { f.setTrashed(true); });
  PropertiesService.getScriptProperties().setProperty('ULTIMA_COPIA', hoy);
  return { fecha: hoy, nombre: copia.getName(), url: copia.getUrl() };
}

function copiaDesdeMenu() {
  var r = copiaSeguridad();
  SpreadsheetApp.getUi().alert('Copia de seguridad lista',
    'Se guardó "' + r.nombre + '" en la carpeta "' + CARPETA_COPIAS + '" de tu Google Drive. ' +
    'Se guardan las últimas ' + COPIAS_A_GUARDAR + ' copias.', SpreadsheetApp.getUi().ButtonSet.OK);
}

// --- Nota por voz -----------------------------------------------------------

function accionInterpretarNota(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  var texto = String(d.texto || '').trim();
  if (!texto) throw new Error('No hay nada dictado');
  if (!PropertiesService.getScriptProperties().getProperty('GEMINI_API_KEY')) {
    throw new Error('Falta la clave de Gemini: en la hoja usa Mi Red App → 2. Guardar clave de Gemini.');
  }
  var canal = d.canal === 'whatsapp' ? 'whatsapp' : 'llamada';
  var hoy = hoyISO();
  var respuesta = llamarGemini(promptNota(c, texto, canal, hoy), { temperature: 0.2, json: true });
  if (!respuesta) throw new Error(mensajeGemini());
  return leerNota(respuesta, canal, hoy);
}

// --- Eventos ----------------------------------------------------------------

function hojaEventos() { return crearHoja(HOJA_EVENTOS, ENCABEZADO_EVENTOS, '#d0e0e3'); }
function hojaInvitados() { return crearHoja(HOJA_INVITADOS, ENCABEZADO_INVITADOS, '#d0e0e3'); }

function leerEventos() {
  var h = hojaEventos();
  if (h.getLastRow() < 2) return [];
  return h.getRange(2, 1, h.getLastRow() - 1, ENCABEZADO_EVENTOS.length).getValues()
    .map(function (r, i) {
      return {
        fila: i + 2, id: String(r[0]), nombre: String(r[1]), fecha: aFechaHora(r[2]),
        lugar: String(r[3]), notas: String(r[4])
      };
    }).filter(function (e) { return e.id; });
}

function leerInvitados() {
  var h = hojaInvitados();
  if (h.getLastRow() < 2) return [];
  return h.getRange(2, 1, h.getLastRow() - 1, ENCABEZADO_INVITADOS.length).getValues()
    .map(function (r, i) {
      return {
        fila: i + 2, evento: String(r[0]), sno: String(r[2]), nombre: String(r[3]),
        telefono: String(r[4]), estado: String(r[5]) || 'Invitado', actualizado: aISO(r[6])
      };
    });
}

function plantillasEvento() {
  var m = mensajesPorSegmento();
  var p = {};
  MENSAJES_EVENTO.forEach(function (x) { p[x[0]] = m[PREFIJO_EVENTO + x[0]] || x[1]; });
  return p;
}

/** Eventos: los próximos primero (del más cercano) y luego los pasados. */
function accionEventos() {
  asegurarMensajesSituacion();
  var hoy = hoyISO();
  var invitados = leerInvitados();
  var lista = leerEventos().map(function (e) {
    e.cuenta = contarInvitados(invitados.filter(function (i) { return i.evento === e.id; }));
    return e;
  });
  var proximos = lista.filter(function (e) { return e.fecha.slice(0, 10) >= hoy; })
    .sort(function (a, b) { return a.fecha < b.fecha ? -1 : 1; });
  var pasados = lista.filter(function (e) { return e.fecha.slice(0, 10) < hoy; })
    .sort(function (a, b) { return a.fecha < b.fecha ? 1 : -1; }).slice(0, 30);
  return { eventos: proximos.concat(pasados), plantillas: plantillasEvento() };
}

function buscarEvento(id) {
  var e = leerEventos().filter(function (x) { return x.id === String(id); })[0];
  if (!e) throw new Error('No se encontró el evento');
  return e;
}

function accionEvento(id) {
  var e = buscarEvento(id);
  var contactos = contactosRapidos();
  var porSno = {};
  contactos.forEach(function (c) { porSno[c.sno] = c; });
  var mensajes = mensajesPorSegmento();
  var invitados = leerInvitados().filter(function (i) { return i.evento === e.id; })
    .map(function (i) {
      var c = porSno[i.sno];
      return {
        sno: i.sno, nombre: i.nombre, telefono: i.telefono, estado: i.estado,
        actualizado: i.actualizado, contacto: c ? paraApp(c, mensajes) : null
      };
    });
  e.cuenta = contarInvitados(invitados);
  return { evento: e, invitados: invitados, plantillas: plantillasEvento() };
}

function accionCrearEvento(d) {
  var nombre = String(d.nombre || '').trim();
  if (!nombre) throw new Error('Falta el nombre del evento');
  var cuando = validarCita(d.fecha, d.hora);
  var id = 'E' + Utilities.formatDate(new Date(), zona(), 'yyMMddHHmmss');
  var inicio = Utilities.parseDate(cuando, zona(), 'yyyy-MM-dd HH:mm');
  hojaEventos().appendRow([id, nombre, inicio, String(d.lugar || ''), String(d.notas || ''),
    aFechaHoja(hoyISO())]);
  hojaEventos().getRange(hojaEventos().getLastRow(), 3).setNumberFormat('dd/mm/yyyy hh:mm');
  var calendario = false;
  try {
    var minutos = Math.min(Math.max(Number(d.minutos) || 90, 15), 480);
    var ev = CalendarApp.getDefaultCalendar().createEvent(nombre, inicio,
      new Date(inicio.getTime() + minutos * 60000),
      { location: String(d.lugar || ''), description: String(d.notas || '') + '\n\n(Creado desde Mi Red)' });
    ev.addPopupReminder(60);
    calendario = true;
  } catch (e) { /* sin permiso del calendario: queda en la hoja */ }
  return { evento: buscarEvento(id), calendario: calendario };
}

/** Agrega invitados (los que ya estaban no se repiten). */
function accionInvitar(d) {
  var e = buscarEvento(d.id);
  var ya = {};
  leerInvitados().forEach(function (i) { if (i.evento === e.id) ya[i.sno] = true; });
  var hoy = hoyISO();
  var filas = [];
  (d.contactos || []).slice(0, 200).forEach(function (x) {
    if (ya[String(x.sno)]) return;
    var c = buscarContacto(x.sno, x.fila);
    if (!c) return;
    ya[c.sno] = true;
    filas.push([e.id, e.nombre, c.sno, c.nombre, c.telefono, 'Invitado', aFechaHoja(hoy)]);
    var linea = ddmm(hoy) + ' Invitado a "' + e.nombre + '"';
    var cambios = { notas: c.notas ? c.notas + '\n' + linea : linea };
    escribirCambios(c.fila, cambios);
    actualizarCache(conCambios(c, cambios));
  });
  if (filas.length) {
    var h = hojaInvitados();
    h.getRange(h.getLastRow() + 1, 1, filas.length, ENCABEZADO_INVITADOS.length).setValues(filas);
  }
  return { agregados: filas.length };
}

/** Invitado → Confirmó / Asistió / No asistió. Asistió deja el seguimiento listo. */
function accionEstadoInvitado(d) {
  var e = buscarEvento(d.id);
  var estado = String(d.estado || '');
  var hoy = hoyISO();
  var i = leerInvitados().filter(function (x) { return x.evento === e.id && x.sno === String(d.sno); })[0];
  if (!i) throw new Error('Esa persona no está invitada a este evento');
  var c = buscarContacto(d.sno, d.fila);
  var cambios = cambiosPorInvitado(c || { notas: '', estado: '' }, e, estado, hoy);
  hojaInvitados().getRange(i.fila, 6, 1, 2).setValues([[estado, aFechaHoja(hoy)]]);
  if (c) {
    if (cambios.secuencia !== undefined) asegurarColumna('secuencia', '#fff2cc');
    escribirCambios(c.fila, cambios);
    actualizarCache(conCambios(c, cambios));
  }
  return { estado: estado, contacto: c ? paraApp(conCambios(c, cambios), mensajesPorSegmento()) : null };
}

// --- Limpieza -----------------------------------------------------------------

function ignoradosLimpieza() {
  try {
    return JSON.parse(PropertiesService.getScriptProperties().getProperty('LIMPIEZA_IGNORADOS') || '{}');
  } catch (e) { return {}; }
}

function accionLimpieza(d) {
  var p = problemasDeLimpieza(contactosRapidos(), ignoradosLimpieza());
  var mensajes = mensajesPorSegmento();
  var app = function (c) { return paraApp(c, mensajes); };
  var limite = Math.min(Number(d && d.limite) || 100, 300);
  return {
    total: {
      duplicados: p.duplicados.length, incompletos: p.incompletos.length,
      sinFormato: p.sinFormato.length, sinNombre: p.sinNombre.length
    },
    duplicados: p.duplicados.slice(0, limite).map(function (g) {
      return { clave: g.clave, contactos: g.contactos.map(app) };
    }),
    incompletos: p.incompletos.slice(0, limite).map(app),
    sinFormato: p.sinFormato.slice(0, limite).map(function (c) {
      var o = app(c);
      o.corregido = formatearTelefono(c.telefono);
      return o;
    }),
    sinNombre: p.sinNombre.slice(0, limite).map(app)
  };
}

function registrarLimpieza(filas) {
  if (!filas.length) return;
  var h = crearHoja(HOJA_LIMPIEZA, ENCABEZADO_LIMPIEZA, '#ead1dc');
  h.getRange(h.getLastRow() + 1, 1, filas.length, ENCABEZADO_LIMPIEZA.length).setValues(filas);
}

/** Pone el +57 a los números (todos o los elegidos), en una sola escritura. */
function accionCorregirFormato(d) {
  var h = hojaContactos();
  var total = h.getLastRow() - 1;
  if (total < 1) return { corregidos: 0 };
  var rango = h.getRange(2, COL.telefono, total, 1);
  var telefonos = rango.getValues();
  var nombres = h.getRange(2, COL.nombre, total, 1).getValues();
  var snos = h.getRange(2, COL.sno, total, 1).getValues();
  var elegidos = null;
  if (!d.todos) {
    elegidos = {};
    (d.contactos || []).forEach(function (x) { elegidos[String(x.sno)] = true; });
  }
  var hoy = aFechaHoja(hoyISO());
  var registro = [];
  telefonos.forEach(function (r, i) {
    var sno = String(snos[i][0]);
    if (elegidos && !elegidos[sno]) return;
    var antes = String(r[0]).trim();
    var digitos = antes.replace(/\D/g, '');
    if (!(digitos.length === 10 && digitos.charAt(0) === '3')) return;
    var despues = formatearTelefono(antes);
    r[0] = despues;
    registro.push([hoy, sno, String(nombres[i][0]), 'Formato +57', antes, despues]);
  });
  if (registro.length) {
    rango.setValues(telefonos);
    registrarLimpieza(registro);
    olvidarCache();
  }
  return { corregidos: registro.length };
}

function accionCambiarTelefono(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  var nuevo = formatearTelefono(d.telefono);
  if (nuevo.replace(/\D/g, '').length < 7) throw new Error('El número es muy corto');
  escribirCambios(c.fila, { telefono: nuevo });
  registrarLimpieza([[aFechaHoja(hoyISO()), c.sno, c.nombre, 'Teléfono corregido', c.telefono, nuevo]]);
  var actualizado = conCambios(c, { telefono: nuevo });
  actualizarCache(actualizado);
  return { contacto: paraApp(actualizado, mensajesPorSegmento()) };
}

/** Une duplicados: el elegido se queda con las notas y conteos; los otros se borran (copia en Borrados). */
function accionUnirDuplicados(d) {
  var queda = buscarContacto(d.mantener && d.mantener.sno, d.mantener && d.mantener.fila);
  if (!queda) throw new Error('No se encontró el contacto que se queda');
  var quitados = (d.quitar || []).map(function (x) { return buscarContacto(x.sno, x.fila); })
    .filter(function (c) { return c && c.sno !== queda.sno; });
  if (!quitados.length) throw new Error('No hay duplicados para unir');
  escribirCambios(queda.fila, unirContactos(queda, quitados));
  var hoy = aFechaHoja(hoyISO());
  registrarLimpieza(quitados.map(function (q) {
    return [hoy, q.sno, q.nombre, 'Unido con SNo ' + queda.sno + ' (copia en Borrados)', q.telefono, queda.nombre];
  }));
  // De abajo hacia arriba, para que no cambien las filas que faltan.
  quitados.sort(function (a, b) { return b.fila - a.fila; }).forEach(function (q) {
    borrarFila(buscarContacto(q.sno, q.fila));
  });
  olvidarCache();
  return { unidos: quitados.length };
}

/** "Está bien así": no vuelve a salir en la limpieza. */
function accionIgnorarLimpieza(d) {
  var clave = String(d.clave || '');
  if (!/^[di]:[\w]{1,20}$/.test(clave)) throw new Error('Clave no válida');
  var ign = ignoradosLimpieza();
  ign[clave] = true;
  var texto = JSON.stringify(ign);
  if (texto.length < 8000) PropertiesService.getScriptProperties().setProperty('LIMPIEZA_IGNORADOS', texto);
  return { ok: true };
}

function accionDiario() {
  var h = libro().getSheetByName(HOJA_DIARIO);
  if (!h || h.getLastRow() < 2) return [];
  return h.getRange(2, 1, h.getLastRow() - 1, ENCABEZADO_DIARIO.length).getValues()
    .map(function (r) {
      return {
        fecha: aISO(r[0]), bloqueAsignado: r[1], contactadosBloque: r[2],
        pasanAlSiguiente: r[3], llamadas: r[4], whatsapps: r[5], contestaron: r[6],
        noContestaron: r[7], equivocados: r[8], interesados: r[9], resumen: String(r[10])
      };
    })
    .filter(function (r) { return r.fecha; })
    .sort(function (a, b) { return a.fecha < b.fecha ? 1 : -1; })
    .slice(0, 60);
}

// ---------------------------------------------------------------------------
// Socios: tu equipo directo, los seguimientos de cada uno y su producción
// ---------------------------------------------------------------------------

var HOJA_SOCIOS = 'Socios';
var ENCABEZADO_SOCIOS = ['ID', 'Nombre', 'Teléfono', 'Inicio', 'Rango', 'Meta del mes (puntos)', 'Notas', 'Activo (Sí/No)',
  'Socio de (ID)'];
/** ID con el que se guardan tus propios puntos en "Producción de socios". */
var ID_YO = 'YO';
var HOJA_SEG_SOCIOS = 'Seguimientos de socios';
var ENCABEZADO_SEG_SOCIOS = ['ID', 'Socio ID', 'Socio', 'Nombre', 'Teléfono', 'Presentación', 'Estado',
  'Próximo paso', 'Próximo seguimiento', 'Notas', 'Creado', 'Actualizado'];
var HOJA_PROD_SOCIOS = 'Producción de socios';
var ENCABEZADO_PROD_SOCIOS = ['Fecha', 'Socio ID', 'Socio', 'Tipo', 'Cantidad', 'Valor', 'Notas'];
var TIPOS_PRODUCCION = ['Puntos', 'Venta', 'Inscripción'];
var ESTADOS_SEG_SOCIO = ['Presentado', 'En seguimiento', 'Interesado', 'Inscrito', 'No interesado'];
var ESTADOS_SEG_CERRADOS = ['Inscrito', 'No interesado'];

// --- Lógica pura ---------------------------------------------------------------

/** Socios que coinciden con un nombre escrito ("andres", "Andrés Gómez"). */
function buscarSocios(socios, nombre) {
  var q = normalizar(nombre).replace(/\s+/g, ' ').trim();
  if (!q) return [];
  var exactos = socios.filter(function (s) { return normalizar(s.nombre).trim() === q; });
  if (exactos.length) return exactos;
  var palabras = q.split(' ');
  return socios.filter(function (s) {
    var n = normalizar(s.nombre);
    var suyas = n.split(/\s+/);
    return palabras.every(function (p) {
      return suyas.some(function (w) { return w === p || (p.length >= 3 && w.indexOf(p) === 0); });
    });
  });
}

/** Siguiente paso de un seguimiento según la fecha de la presentación (días 1, 3 y 7). */
function pasoSeguimientoSocio(presentacion, hoy) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(presentacion || '')) return { fecha: hoy, paso: 'Hacer seguimiento' };
  var s = siguientePasoSecuencia(presentacion, hoy, true);
  return s ? { fecha: s.fecha, paso: s.paso } : { fecha: hoy, paso: 'Pedir la decisión' };
}

/** Totales de producción de un mes 'aaaa-mm'. */
function resumenProduccion(registros, mes) {
  var r = { puntos: 0, ventas: 0, unidades: 0, inscripciones: 0, registros: 0 };
  registros.forEach(function (x) {
    if (String(x.fecha).slice(0, 7) !== mes) return;
    r.registros++;
    if (x.tipo === 'Puntos') r.puntos += Number(x.cantidad) || 0;
    else if (x.tipo === 'Venta') { r.ventas += Number(x.valor) || 0; r.unidades += Number(x.cantidad) || 0; }
    else if (x.tipo === 'Inscripción') r.inscripciones += Number(x.cantidad) || 1;
  });
  return r;
}

/** IDs de todo el equipo debajo de un socio (sus socios, los socios de ellos…). */
function equipoDe(socios, id) {
  var vistos = {};
  var lista = [];
  var pendientes = [String(id)];
  while (pendientes.length) {
    var actual = pendientes.shift();
    socios.forEach(function (s) {
      if (s.socioDe === actual && !vistos[s.id] && s.id !== String(id)) {
        vistos[s.id] = true;
        lista.push(s.id);
        pendientes.push(s.id);
      }
    });
  }
  return lista;
}

/** ¿Poner a "socioDe" como patrocinador de "id" haría un círculo? */
function haceCirculo(socios, id, socioDe) {
  if (!socioDe) return false;
  if (String(socioDe) === String(id)) return true;
  return equipoDe(socios, id).indexOf(String(socioDe)) >= 0;
}

/** Resumen de un socio para el panel. */
function resumenSocio(socio, seguimientos, produccion, hoy) {
  var suyos = seguimientos.filter(function (f) { return f.socioId === socio.id; });
  var activos = suyos.filter(function (f) { return ESTADOS_SEG_CERRADOS.indexOf(f.estado) < 0; });
  var prod = produccion.filter(function (p) { return p.socioId === socio.id; });
  var mes = hoy.slice(0, 7);
  var actual = resumenProduccion(prod, mes);
  var fechas = prod.map(function (p) { return p.fecha; })
    .concat(suyos.map(function (f) { return f.actualizado || f.creado; })).filter(Boolean).sort();
  return {
    seguimientos: suyos.length,
    activos: activos.length,
    paraHoy: activos.filter(function (f) { return f.proximo && f.proximo <= hoy; }).length,
    interesados: suyos.filter(function (f) { return f.estado === 'Interesado'; }).length,
    inscritos: suyos.filter(function (f) { return f.estado === 'Inscrito'; }).length,
    mes: actual,
    mesAnterior: resumenProduccion(prod, mesAnterior(mes, 1)),
    avanceMeta: socio.meta > 0 ? Math.round(actual.puntos / socio.meta * 100) : null,
    ultimaActividad: fechas.length ? fechas[fechas.length - 1] : '',
    diasSinActividad: fechas.length ? diasEntre(fechas[fechas.length - 1], hoy) : null
  };
}

/** Lo que se le pide a Gemini: convertir la instrucción en acciones (los teléfonos van como [T1]). */
function promptSocios(texto, hoy) {
  return 'Eres el asistente de un líder de network marketing (Gano Excel) en Colombia. Hoy es ' +
    DIAS_SEMANA[diaSemana(hoy)] + ' ' + hoy + '. Convierte la instrucción en un JSON con la lista "acciones". ' +
    'No respondas otra cosa. Tipos de acción:\n' +
    '1) {"tipo":"seguimientos","socio":"nombre del socio dueño de esos prospectos","personas":[{"nombre":"","telefono":""}],' +
    '"fecha":"aaaa-mm-dd de la presentación o \"\"","estado":"uno de ' + ESTADOS_SEG_SOCIO.join(', ') + ' o \"\"","nota":""}\n' +
    '2) {"tipo":"produccion","socio":"","produccionTipo":"Puntos, Venta o Inscripción","cantidad":número,' +
    '"valor":número en pesos o 0,"fecha":"aaaa-mm-dd o \"\"","nota":""}\n' +
    '3) {"tipo":"socio","nombre":"","telefono":"","rango":"","meta":número de puntos o 0,"de":"nombre de su patrocinador o \"\""} ' +
    '(si pide crear un socio, o dice que alguien es socio de otro socio: "Pedro entró con Andrés" → nombre Pedro, de Andrés; ' +
    'si es socio directo del líder, "de" va vacío)\n' +
    'Reglas: calcula fechas como "ayer", "el sábado" o "3 de enero" a partir de hoy; los teléfonos vienen ' +
    'como [T1], [T2]: cópialos tal cual en "telefono"; nombres con mayúscula inicial; no inventes datos; ' +
    '"puntos", "PV" o "volumen" es produccionTipo Puntos; "cajas" o "vendió" es Venta (cantidad = unidades).\n' +
    'Instrucción: ' + String(texto).slice(0, 1500);
}

function quitarTelefonos(texto) {
  var telefonos = [];
  var limpio = String(texto || '').replace(/\+?\d[\d\s().-]{6,}\d/g, function (m) {
    telefonos.push(m.trim());
    return '[T' + telefonos.length + ']';
  });
  return { texto: limpio, telefonos: telefonos };
}

/**
 * Valida lo que devolvió Gemini y busca cada socio por nombre.
 * Devuelve {acciones, avisos}; cada acción trae socioId (si es uno solo),
 * opciones (si hay varios) o socioNuevo (si no existe).
 */
function leerPlanSocios(respuesta, hoy, socios, telefonos) {
  var limpio = String(respuesta || '').replace(/^```(json)?/i, '').replace(/```\s*$/, '').trim();
  var j;
  try { j = JSON.parse(limpio); } catch (e) { throw new Error('No entendí la instrucción. Prueba con otras palabras.'); }
  var lista = Array.isArray(j) ? j : (j && j.acciones) || [];
  var fecha = function (f) {
    f = String(f || '').trim();
    return /^\d{4}-\d{2}-\d{2}$/.test(f) && f >= sumarDias(hoy, -730) && f <= sumarDias(hoy, 366) ? f : '';
  };
  var tel = function (t) {
    var m = String(t || '').match(/^\[T(\d+)\]$/);
    var v = m ? telefonos[Number(m[1]) - 1] || '' : '';
    return v ? formatearTelefono(v) : '';
  };
  var nombreLimpio = function (n) { return String(n || '').replace(/\s+/g, ' ').trim().slice(0, 80); };
  var creados = {};
  var avisos = [];
  var socioDe = function (texto) {
    var nombre = nombreLimpio(texto);
    if (!nombre) return { socioTexto: '', socioId: '', opciones: [], socioNuevo: false };
    var hallados = buscarSocios(socios, nombre);
    if (hallados.length === 1) return { socioTexto: nombre, socioId: hallados[0].id, socioNombre: hallados[0].nombre, opciones: [], socioNuevo: false };
    if (hallados.length > 1) {
      avisos.push('Hay varios socios que coinciden con "' + nombre + '": elige cuál.');
      return { socioTexto: nombre, socioId: '', opciones: hallados.map(function (s) { return { id: s.id, nombre: s.nombre }; }), socioNuevo: false };
    }
    if (!creados[normalizar(nombre)]) avisos.push('"' + nombre + '" no está en tus socios: se agregará como socio nuevo.');
    creados[normalizar(nombre)] = true;
    return { socioTexto: nombre, socioId: '', socioNombre: nombre, opciones: [], socioNuevo: true };
  };
  var acciones = [];
  lista.slice(0, 20).forEach(function (a) {
    if (!a || typeof a !== 'object') return;
    if (a.tipo === 'seguimientos') {
      var personas = (a.personas || []).map(function (p) {
        return typeof p === 'string' ? { nombre: nombreLimpio(p), telefono: '' } : { nombre: nombreLimpio(p.nombre), telefono: tel(p.telefono) };
      }).filter(function (p) { return p.nombre; }).slice(0, 50);
      if (!personas.length) return;
      var x = socioDe(a.socio);
      x.tipo = 'seguimientos';
      x.personas = personas;
      x.fecha = fecha(a.fecha);
      x.estado = ESTADOS_SEG_SOCIO.indexOf(a.estado) >= 0 ? a.estado : 'Presentado';
      if (!x.fecha && x.estado === 'Presentado') x.estado = 'En seguimiento';
      x.nota = String(a.nota || '').trim().slice(0, 300);
      if (!x.socioTexto) avisos.push('No dijiste de qué socio son ' + personas.map(function (p) { return p.nombre; }).join(', ') + ': elige el socio.');
      acciones.push(x);
    } else if (a.tipo === 'produccion') {
      var t = TIPOS_PRODUCCION.indexOf(a.produccionTipo) >= 0 ? a.produccionTipo : '';
      var cantidad = Math.max(0, Number(a.cantidad) || 0);
      var valor = Math.max(0, Number(a.valor) || 0);
      if (!t || (!cantidad && !valor && t !== 'Inscripción')) return;
      var y = socioDe(a.socio);
      y.tipo = 'produccion';
      y.produccionTipo = t;
      y.cantidad = t === 'Inscripción' && !cantidad ? 1 : cantidad;
      y.valor = valor;
      y.fecha = fecha(a.fecha) || hoy;
      y.nota = String(a.nota || '').trim().slice(0, 300);
      if (!y.socioTexto) avisos.push('No dijiste de qué socio es la producción: elige el socio.');
      acciones.push(y);
    } else if (a.tipo === 'socio') {
      var nombre = nombreLimpio(a.nombre);
      if (!nombre) return;
      var ya = buscarSocios(socios, nombre);
      var de = nombreLimpio(a.de);
      var accion = { tipo: 'socio', nombre: nombre, telefono: tel(a.telefono), rango: String(a.rango || '').slice(0, 40),
        meta: Math.max(0, Number(a.meta) || 0), socioDe: '', socioDeNombre: '', socioDeNuevo: false, id: '' };
      if (ya.length === 1 && de) {
        accion.id = ya[0].id;
        accion.nombre = ya[0].nombre;
      } else if (ya.length) {
        avisos.push(nombre + ' ya está en tus socios.');
        return;
      }
      if (de) {
        var pat = buscarSocios(socios, de);
        if (pat.length === 1) {
          accion.socioDe = pat[0].id;
          accion.socioDeNombre = pat[0].nombre;
        } else {
          accion.socioDeNombre = pat.length ? pat[0].nombre : de;
          accion.socioDeNuevo = !pat.length;
          if (pat.length > 1) avisos.push('Hay varios socios que coinciden con "' + de + '": se usará ' + pat[0].nombre + '.');
          if (pat.length > 1) accion.socioDe = pat[0].id;
        }
      }
      creados[normalizar(nombre)] = true;
      acciones.push(accion);
    }
  });
  // Un socio que se crea explícitamente no necesita el aviso de "socio nuevo".
  acciones.forEach(function (a) {
    if (a.socioNuevo && acciones.some(function (b) { return b.tipo === 'socio' && normalizar(b.nombre) === normalizar(a.socioTexto); })) {
      avisos = avisos.filter(function (m) { return m.indexOf('"' + a.socioTexto + '" no está') !== 0; });
    }
  });
  if (!acciones.length) throw new Error('No encontré qué agregar. Ejemplo: "agrega a Carlos y Andrea, seguimientos de Andrés, presentados el 3 de enero".');
  return { acciones: acciones, avisos: avisos };
}

// --- Acceso a la hoja ---------------------------------------------------------------

function hojaSocios() {
  var h = crearHoja(HOJA_SOCIOS, ENCABEZADO_SOCIOS, '#d9d2e9');
  // Hojas creadas antes de la columna "Socio de (ID)".
  var n = ENCABEZADO_SOCIOS.length;
  if (h.getMaxColumns() < n) h.insertColumnsAfter(h.getMaxColumns(), n - h.getMaxColumns());
  if (!h.getRange(1, n).getValue()) {
    h.getRange(1, n).setValue(ENCABEZADO_SOCIOS[n - 1]).setFontWeight('bold').setBackground('#d9d2e9');
  }
  return h;
}

/** Filas de datos de una pestaña con un ancho fijo (rellena columnas que falten). */
function filasDe(h, ancho) {
  if (!h || h.getLastRow() < 2) return [];
  var cols = Math.max(1, Math.min(ancho, h.getLastColumn()));
  return h.getRange(2, 1, h.getLastRow() - 1, cols).getValues().map(function (r) {
    while (r.length < ancho) r.push('');
    return r;
  });
}
function hojaSegSocios() { return crearHoja(HOJA_SEG_SOCIOS, ENCABEZADO_SEG_SOCIOS, '#d9d2e9'); }
function hojaProdSocios() { return crearHoja(HOJA_PROD_SOCIOS, ENCABEZADO_PROD_SOCIOS, '#d9d2e9'); }

function nuevoId(prefijo) { return prefijo + Utilities.getUuid().replace(/-/g, '').slice(0, 8); }

function leerSocios(incluirInactivos) {
  return filasDe(libro().getSheetByName(HOJA_SOCIOS), ENCABEZADO_SOCIOS.length).map(function (r, i) {
    return {
      fila: i + 2, id: String(r[0]), nombre: String(r[1]).trim(), telefono: String(r[2]), inicio: aISO(r[3]),
      rango: String(r[4]), meta: valorNumero(r[5]), notas: String(r[6]),
      activo: String(r[7]).trim().toLowerCase() !== 'no', socioDe: String(r[8] || '').trim()
    };
  }).filter(function (s) { return s.id && s.nombre && (incluirInactivos || s.activo); });
}

function leerSegSocios() {
  var h = libro().getSheetByName(HOJA_SEG_SOCIOS);
  if (!h || h.getLastRow() < 2) return [];
  return h.getRange(2, 1, h.getLastRow() - 1, ENCABEZADO_SEG_SOCIOS.length).getValues().map(function (r, i) {
    return {
      fila: i + 2, id: String(r[0]), socioId: String(r[1]), socio: String(r[2]), nombre: String(r[3]),
      telefono: String(r[4]), presentacion: aISO(r[5]), estado: String(r[6]) || 'En seguimiento',
      proximoPaso: String(r[7]), proximo: aISO(r[8]), notas: String(r[9]), creado: aISO(r[10]), actualizado: aISO(r[11])
    };
  }).filter(function (f) { return f.id && f.nombre; });
}

function leerProdSocios() {
  var h = libro().getSheetByName(HOJA_PROD_SOCIOS);
  if (!h || h.getLastRow() < 2) return [];
  return h.getRange(2, 1, h.getLastRow() - 1, ENCABEZADO_PROD_SOCIOS.length).getValues().map(function (r, i) {
    return {
      fila: i + 2, fecha: aISO(r[0]), socioId: String(r[1]), socio: String(r[2]), tipo: String(r[3]),
      cantidad: valorNumero(r[4]), valor: valorNumero(r[5]), notas: String(r[6])
    };
  }).filter(function (p) { return p.fecha && p.socioId; });
}

function segParaApp(f) {
  return { id: f.id, socioId: f.socioId, socio: f.socio, nombre: f.nombre, telefono: f.telefono,
    presentacion: f.presentacion, estado: f.estado, proximoPaso: f.proximoPaso, proximo: f.proximo,
    notas: f.notas.slice(-800), creado: f.creado, actualizado: f.actualizado };
}

/** Seguimientos de socios que tocan hoy (para la pantalla Hoy). */
function seguimientosSociosHoy(hoy) {
  return leerSegSocios().filter(function (f) {
    return ESTADOS_SEG_CERRADOS.indexOf(f.estado) < 0 && f.proximo && f.proximo <= hoy;
  }).length;
}

// --- Acciones -------------------------------------------------------------------

function accionSocios() {
  var hoy = hoyISO();
  var socios = leerSocios();
  var seg = leerSegSocios();
  var prod = leerProdSocios();
  var mesActual = hoy.slice(0, 7);
  var ids0 = {};
  socios.forEach(function (s) { ids0[s.id] = s; });
  var lista = socios.map(function (s) {
    return socioParaApp(s, socios, seg, prod, hoy, ids0);
  }).sort(function (a, b) {
    return b.resumen.paraHoy - a.resumen.paraHoy || b.resumen.mes.puntos - a.resumen.mes.puntos ||
      (a.nombre < b.nombre ? -1 : 1);
  });
  var mes = hoy.slice(0, 7);
  var ids = {};
  socios.forEach(function (s) { ids[s.id] = true; });
  var delEquipo = prod.filter(function (p) { return ids[p.socioId]; });
  return {
    hoy: hoy, mes: mes, socios: lista,
    totales: {
      mes: resumenProduccion(delEquipo, mes),
      mesAnterior: resumenProduccion(delEquipo, mesAnterior(mes, 1)),
      paraHoy: lista.reduce(function (n, s) { return n + s.resumen.paraHoy; }, 0),
      activos: lista.reduce(function (n, s) { return n + s.resumen.activos; }, 0)
    }
  };
}

function socioParaApp(s, socios, seg, prod, hoy, porId) {
  var r = resumenSocio(s, seg, prod, hoy);
  var equipo = equipoDe(socios, s.id);
  var grupo = {};
  grupo[s.id] = true;
  equipo.forEach(function (x) { grupo[x] = true; });
  r.equipo = socios.filter(function (x) { return x.socioDe === s.id; }).length;
  r.equipoTotal = equipo.length;
  r.mesGrupo = resumenProduccion(prod.filter(function (p) { return grupo[p.socioId]; }), hoy.slice(0, 7));
  var patrocinador = s.socioDe && porId[s.socioDe];
  return { id: s.id, nombre: s.nombre, telefono: s.telefono, inicio: s.inicio, rango: s.rango, meta: s.meta,
    notas: s.notas, activo: s.activo, socioDe: patrocinador ? s.socioDe : '',
    socioDeNombre: patrocinador ? patrocinador.nombre : '', resumen: r };
}

function buscarSocioPorId(id) {
  var s = leerSocios(true).filter(function (x) { return x.id === String(id); })[0];
  if (!s) throw new Error('No se encontró el socio');
  return s;
}

function accionSocio(d) {
  var hoy = hoyISO();
  var todos = leerSocios(true);
  var s = todos.filter(function (x) { return x.id === String(d.id); })[0];
  if (!s) throw new Error('No se encontró el socio');
  var porId = {};
  todos.forEach(function (x) { porId[x.id] = x; });
  var seg = leerSegSocios();
  var prod = leerProdSocios();
  var suyos = seg.filter(function (f) { return f.socioId === s.id; }).sort(function (a, b) {
    var ca = ESTADOS_SEG_CERRADOS.indexOf(a.estado) >= 0 ? 1 : 0;
    var cb = ESTADOS_SEG_CERRADOS.indexOf(b.estado) >= 0 ? 1 : 0;
    return ca - cb || ((a.proximo || '9') < (b.proximo || '9') ? -1 : (a.proximo || '9') > (b.proximo || '9') ? 1 : 0);
  });
  var suProd = prod.filter(function (p) { return p.socioId === s.id; });
  var meses = [];
  for (var i = 5; i >= 0; i--) {
    var m = mesAnterior(hoy.slice(0, 7), i);
    var r = resumenProduccion(suProd, m);
    r.mes = m;
    meses.push(r);
  }
  return {
    hoy: hoy,
    socio: socioParaApp(s, todos, seg, prod, hoy, porId),
    equipo: todos.filter(function (x) { return x.socioDe === s.id && x.activo; }).map(function (x) {
      return socioParaApp(x, todos, seg, prod, hoy, porId);
    }),
    seguimientos: suyos.map(segParaApp),
    produccion: suProd.sort(function (a, b) { return a.fecha < b.fecha ? 1 : -1; }).slice(0, 100)
      .map(function (p) { return { fecha: p.fecha, tipo: p.tipo, cantidad: p.cantidad, valor: p.valor, notas: p.notas }; }),
    meses: meses
  };
}

/** Crea o cambia un socio. */
function accionGuardarSocio(d) {
  var nombre = String(d.nombre || '').replace(/\s+/g, ' ').trim().slice(0, 80);
  if (!nombre) throw new Error('Falta el nombre del socio');
  var h = hojaSocios();
  var inicio = /^\d{4}-\d{2}-\d{2}$/.test(String(d.inicio || '')) ? d.inicio : '';
  var todos = leerSocios(true);
  var actual = d.id ? todos.filter(function (x) { return x.id === String(d.id); })[0] : null;
  if (d.id && !actual) throw new Error('No se encontró el socio');
  // "Socio de": sin el dato (versiones anteriores de la app) se deja como estaba.
  var socioDe = d.socioDe === undefined || d.socioDe === null ? (actual ? actual.socioDe : '') : String(d.socioDe).trim();
  if (socioDe && !todos.some(function (x) { return x.id === socioDe; })) throw new Error('No se encontró el patrocinador');
  if (actual && haceCirculo(todos, actual.id, socioDe)) {
    throw new Error('Ese socio está en el equipo de ' + actual.nombre + ': no puede ser su patrocinador');
  }
  var fila = [nombre, formatearTelefono(d.telefono), aFechaHoja(inicio), String(d.rango || '').slice(0, 40),
    Math.max(0, valorNumero(d.meta)), String(d.notas || '').slice(0, 500), d.activo === false ? 'No' : 'Sí', socioDe];
  if (actual) {
    h.getRange(actual.fila, 2, 1, fila.length).setValues([fila]);
    return { id: actual.id };
  }
  var repetido = todos.filter(function (x) { return normalizar(x.nombre) === normalizar(nombre); })[0];
  if (repetido) throw new Error(repetido.nombre + ' ya está en tus socios');
  var id = nuevoId('S');
  h.appendRow([id].concat(fila));
  return { id: id };
}

/** Cambia solo la columna "Socio de (ID)" de un socio. */
function ponerPatrocinador(id, socioDe) {
  var todos = leerSocios(true);
  var s = todos.filter(function (x) { return x.id === String(id); })[0];
  if (!s) throw new Error('No se encontró el socio');
  if (haceCirculo(todos, s.id, socioDe)) throw new Error('Ese patrocinador está en el equipo de ' + s.nombre);
  hojaSocios().getRange(s.fila, ENCABEZADO_SOCIOS.length).setValue(String(socioDe || ''));
}

/** El socio con ese nombre; si no existe, lo crea (creado = true). */
function crearSocioSiFalta(nombre, extra) {
  var ya = leerSocios(true).filter(function (x) { return normalizar(x.nombre) === normalizar(nombre); })[0];
  if (ya) return { socio: ya, creado: false };
  var r = accionGuardarSocio({ nombre: nombre, telefono: (extra || {}).telefono, rango: (extra || {}).rango,
    meta: (extra || {}).meta, inicio: hoyISO(), socioDe: (extra || {}).socioDe || '' });
  return { socio: buscarSocioPorId(r.id), creado: true };
}

/** Agrega prospectos (seguimientos) de un socio. */
function accionAgregarSeguimientosSocio(d) {
  var s = buscarSocioPorId(d.socioId);
  var hoy = hoyISO();
  var presentacion = /^\d{4}-\d{2}-\d{2}$/.test(String(d.fecha || '')) ? d.fecha : '';
  var estado = ESTADOS_SEG_SOCIO.indexOf(d.estado) >= 0 ? d.estado : (presentacion ? 'Presentado' : 'En seguimiento');
  var paso = pasoSeguimientoSocio(presentacion, hoy);
  var nota = String(d.nota || '').trim();
  var filas = (d.personas || []).slice(0, 50).map(function (p) {
    var nombre = String(p.nombre || '').replace(/\s+/g, ' ').trim().slice(0, 80);
    if (!nombre) return null;
    var notas = presentacion ? ddmm(hoy) + ' Presentación el ' + ddmm(presentacion) + (nota ? ' – ' + nota : '') : (nota ? ddmm(hoy) + ' ' + nota : '');
    return [nuevoId('F'), s.id, s.nombre, nombre, formatearTelefono(p.telefono), aFechaHoja(presentacion), estado,
      paso.paso, aFechaHoja(paso.fecha), notas, aFechaHoja(hoy), aFechaHoja(hoy)];
  }).filter(Boolean);
  if (!filas.length) throw new Error('Escribe al menos un nombre');
  var h = hojaSegSocios();
  h.getRange(h.getLastRow() + 1, 1, filas.length, ENCABEZADO_SEG_SOCIOS.length).setValues(filas);
  return { agregados: filas.length, socio: s.nombre };
}

/** Cambia un seguimiento de socio: estado, próximo paso, fecha y nota. */
function accionSeguimientoSocio(d) {
  var f = leerSegSocios().filter(function (x) { return x.id === String(d.id); })[0];
  if (!f) throw new Error('No se encontró el seguimiento');
  var hoy = hoyISO();
  var estado = ESTADOS_SEG_SOCIO.indexOf(d.estado) >= 0 ? d.estado : f.estado;
  var proximo = d.proximo === '' ? '' : /^\d{4}-\d{2}-\d{2}$/.test(String(d.proximo || '')) ? d.proximo : f.proximo;
  var paso = d.proximoPaso !== undefined ? String(d.proximoPaso).slice(0, 150) : f.proximoPaso;
  if (ESTADOS_SEG_CERRADOS.indexOf(estado) >= 0 && ESTADOS_SEG_CERRADOS.indexOf(f.estado) < 0 && d.proximo === undefined) {
    proximo = '';
    paso = estado === 'Inscrito' ? 'Inscrito 🎉' : '';
  }
  var linea = [estado !== f.estado ? estado : '', String(d.nota || '').trim()].filter(Boolean).join(' – ');
  var notas = linea ? (f.notas ? f.notas + '\n' : '') + ddmm(hoy) + ' ' + linea : f.notas;
  hojaSegSocios().getRange(f.fila, 5, 1, 8).setValues([[
    d.telefono !== undefined ? formatearTelefono(d.telefono) : f.telefono, aFechaHoja(f.presentacion), estado, paso,
    aFechaHoja(proximo), notas, aFechaHoja(f.creado), aFechaHoja(hoy)]]);
  var x = leerSegSocios().filter(function (y) { return y.id === f.id; })[0];
  return { seguimiento: segParaApp(x) };
}

/** Registra producción de un socio: puntos, una venta o una inscripción. */
function accionProduccionSocio(d) {
  var s = buscarSocioPorId(d.socioId);
  var tipo = TIPOS_PRODUCCION.indexOf(d.tipo) >= 0 ? d.tipo : '';
  if (!tipo) throw new Error('Elige Puntos, Venta o Inscripción');
  var cantidad = Math.max(0, valorNumero(d.cantidad));
  var valor = Math.max(0, valorNumero(d.valor));
  if (tipo === 'Inscripción' && !cantidad) cantidad = 1;
  if (!cantidad && !valor) throw new Error('Escribe la cantidad o el valor');
  var hoy = hoyISO();
  var fecha = /^\d{4}-\d{2}-\d{2}$/.test(String(d.fecha || '')) && d.fecha <= hoy ? d.fecha : hoy;
  hojaProdSocios().appendRow([aFechaHoja(fecha), s.id, s.nombre, tipo, cantidad, valor, String(d.nota || '').slice(0, 300)]);
  return { ok: true, socio: s.nombre };
}

/** Instrucción en palabras → acciones para revisar en la app (no guarda nada). */
function accionInterpretarSocios(d) {
  var texto = String(d.texto || '').trim();
  if (!texto) throw new Error('Escribe o dicta lo que quieres agregar');
  if (!PropertiesService.getScriptProperties().getProperty('GEMINI_API_KEY')) {
    throw new Error('Falta la clave de Gemini: en la hoja usa Mi Red App → 2. Guardar clave de Gemini.');
  }
  var hoy = hoyISO();
  var t = quitarTelefonos(texto);
  var respuesta = llamarGemini(promptSocios(t.texto, hoy), { temperature: 0, json: true });
  if (!respuesta) throw new Error(mensajeGemini());
  var plan = leerPlanSocios(respuesta, hoy, leerSocios(true), t.telefonos);
  plan.socios = leerSocios().map(function (s) { return { id: s.id, nombre: s.nombre }; });
  return plan;
}

/** Guarda las acciones que el usuario revisó en la app. */
function accionAplicarPlanSocios(d) {
  var hechos = { socios: 0, seguimientos: 0, produccion: 0 };
  var porNombre = {};
  var conPatrocinador = [];
  (d.acciones || []).slice(0, 20).forEach(function (a) {
    if (a.tipo !== 'socio') return;
    var socio;
    if (a.id) {
      socio = buscarSocioPorId(a.id);
    } else {
      var nuevo = crearSocioSiFalta(String(a.nombre || ''), { telefono: a.telefono, rango: a.rango, meta: a.meta });
      socio = nuevo.socio;
      if (nuevo.creado) hechos.socios++;
    }
    porNombre[normalizar(socio.nombre)] = socio.id;
    if (a.socioDe || a.socioDeNombre) conPatrocinador.push({ id: socio.id, a: a });
  });
  conPatrocinador.forEach(function (x) {
    var sp = String(x.a.socioDe || '') || porNombre[normalizar(x.a.socioDeNombre)];
    if (!sp) {
      var r = crearSocioSiFalta(String(x.a.socioDeNombre));
      if (r.creado) hechos.socios++;
      sp = r.socio.id;
      porNombre[normalizar(r.socio.nombre)] = sp;
    }
    ponerPatrocinador(x.id, sp);
  });
  (d.acciones || []).slice(0, 20).forEach(function (a) {
    if (a.tipo !== 'seguimientos' && a.tipo !== 'produccion') return;
    var id = String(a.socioId || '');
    if (!id) {
      var nombre = String(a.socioNombre || a.socioTexto || '').trim();
      if (!nombre) throw new Error('Falta elegir el socio de una de las acciones');
      id = porNombre[normalizar(nombre)];
      if (!id) {
        var r = crearSocioSiFalta(nombre);
        id = r.socio.id;
        if (r.creado) hechos.socios++;
        porNombre[normalizar(nombre)] = id;
      }
    }
    if (a.tipo === 'seguimientos') {
      hechos.seguimientos += accionAgregarSeguimientosSocio({ socioId: id, personas: a.personas, fecha: a.fecha,
        estado: a.estado, nota: a.nota }).agregados;
    } else {
      accionProduccionSocio({ socioId: id, tipo: a.produccionTipo, cantidad: a.cantidad, valor: a.valor,
        fecha: a.fecha, nota: a.nota });
      hechos.produccion++;
    }
  });
  return hechos;
}

// ---------------------------------------------------------------------------
// Competencia del equipo, plan de rango, recompra, objeciones y confirmar citas
// ---------------------------------------------------------------------------

var HOJA_OBJECIONES = 'Objeciones';
var ENCABEZADO_OBJECIONES = ['Objeción', 'Respuesta', 'Veces usada', 'Creada'];

// --- Lógica pura ---------------------------------------------------------------

/** Puntos, inscritos y seguimientos de cada socio en un mes 'aaaa-mm'. */
function tablaCompetencia(socios, seguimientos, produccion, mes) {
  return socios.map(function (s) {
    var prod = resumenProduccion(produccion.filter(function (p) { return p.socioId === s.id; }), mes);
    var suyos = seguimientos.filter(function (f) { return f.socioId === s.id; });
    var enMes = function (f) { return String(f || '').slice(0, 7) === mes; };
    var inscritosSeg = suyos.filter(function (f) { return f.estado === 'Inscrito' && enMes(f.actualizado); }).length;
    return {
      id: s.id, nombre: s.nombre, socioDe: s.socioDe || '',
      puntos: prod.puntos, ventas: prod.ventas,
      inscritos: prod.inscripciones + inscritosSeg,
      seguimientos: suyos.filter(function (f) { return enMes(f.actualizado) || enMes(f.creado); }).length,
      nuevos: suyos.filter(function (f) { return enMes(f.creado); }).length
    };
  });
}

/** Días que quedan del mes contando hoy. */
function diasRestantesMes(hoy) {
  var p = hoy.split('-');
  var ultimo = new Date(Date.UTC(+p[0], +p[1], 0)).getUTCDate();
  return ultimo - Number(p[2]) + 1;
}

/**
 * Cuánto falta para el siguiente rango y cómo repartirlo por semana.
 * req = {personal, grupo, activos, umbral}; socios = [{id, nombre, puntos, directo}].
 */
function planRango(req, personal, socios, hoy) {
  var umbral = Number(req.umbral) || 0;
  var grupo = personal + socios.reduce(function (n, s) { return n + (Number(s.puntos) || 0); }, 0);
  var directos = socios.filter(function (s) { return s.directo; });
  var esActivo = function (s) { return umbral > 0 ? s.puntos >= umbral : s.puntos > 0; };
  var activos = directos.filter(esActivo).length;
  var dias = diasRestantesMes(hoy);
  var semanas = Math.max(1, Math.ceil(dias / 7));
  var faltan = {
    personal: Math.max(0, (Number(req.personal) || 0) - personal),
    grupo: Math.max(0, (Number(req.grupo) || 0) - grupo),
    activos: Math.max(0, (Number(req.activos) || 0) - activos)
  };
  var hayMeta = (Number(req.personal) || 0) + (Number(req.grupo) || 0) + (Number(req.activos) || 0) > 0;
  return {
    personal: personal, grupo: grupo, activos: activos,
    diasRestantes: dias, semanasRestantes: semanas,
    faltan: faltan,
    porSemana: { personal: Math.ceil(faltan.personal / semanas), grupo: Math.ceil(faltan.grupo / semanas) },
    cumple: hayMeta && !faltan.personal && !faltan.grupo && !faltan.activos,
    aportes: socios.filter(function (s) { return s.puntos > 0; }).sort(function (a, b) { return b.puntos - a.puntos; })
      .map(function (s) {
        return { id: s.id, nombre: s.nombre, puntos: s.puntos, directo: !!s.directo,
          porcentaje: grupo > 0 ? Math.round(s.puntos / grupo * 100) : 0 };
      }),
    cercaDeActivo: umbral > 0 ? directos.filter(function (s) { return !esActivo(s); })
      .map(function (s) { return { id: s.id, nombre: s.nombre, puntos: s.puntos, faltan: umbral - s.puntos }; })
      .sort(function (a, b) { return a.faltan - b.faltan; }) : []
  };
}

function claveCliente(v) {
  return v.sno ? 's:' + v.sno : 'n:' + normalizar(v.nombre).replace(/\s+/g, ' ').trim();
}

/**
 * Clientes a los que ya les toca volver a comprar: su última venta fue hace
 * "dias" días o más (y no más de 4 veces eso). marcas = {clave: {ultima, listo, hasta}}.
 */
function recomprasPendientes(ventas, hoy, dias, marcas) {
  dias = Math.max(1, Number(dias) || 25);
  var ultimas = {};
  ventas.forEach(function (v) {
    if (v.tipo !== 'Venta' || !(v.sno || String(v.nombre || '').trim())) return;
    var k = claveCliente(v);
    if (!ultimas[k] || v.fecha > ultimas[k].fecha || (v.fecha === ultimas[k].fecha && v.fila > ultimas[k].fila)) ultimas[k] = v;
  });
  return Object.keys(ultimas).map(function (k) {
    var v = ultimas[k];
    return { clave: k, sno: v.sno, nombre: String(v.nombre).trim(), producto: v.producto, ultima: v.fecha,
      dias: diasEntre(v.fecha, hoy) };
  }).filter(function (x) {
    if (x.dias < dias || x.dias > dias * 4 + 30) return false;
    var m = (marcas || {})[x.clave];
    if (m && m.ultima === x.ultima && (m.listo || (m.hasta && hoy < m.hasta))) return false;
    return true;
  }).sort(function (a, b) { return a.dias - b.dias; }).slice(0, 40);
}

function rellenarMensaje(plantilla, datos) {
  return String(plantilla || '').replace(/\{(\w+)\}/g, function (m, k) {
    return datos[k] !== undefined ? String(datos[k]) : m;
  });
}

function promptObjecion(texto, c) {
  return 'Eres un mentor de network marketing (Gano Excel: café y productos con Ganoderma) en Colombia. ' +
    'Un prospecto le acaba de poner una objeción a un emprendedor, en plena conversación. Dale 3 respuestas ' +
    'distintas para decir en voz alta o por WhatsApp: cortas (máximo 3 frases), cálidas, en español de ' +
    'Colombia, que primero validen lo que siente la persona y terminen con una pregunta. No prometas ingresos ' +
    'ni digas que los productos curan enfermedades. Responde SOLO un JSON {"respuestas":["...","...","..."]}.\n' +
    (c ? 'Prospecto: ' + primerNombre(c.nombre) + ' (segmento: ' + (c.segmento || '—') + ', estado: ' +
      (c.estado || 'Pendiente') + ')\nNotas recientes: ' + (sinTelefonos(c.notas).slice(-400) || '—') + '\n' : '') +
    'Lo que dijo: ' + sinTelefonos(texto).slice(0, 600);
}

function leerObjecion(texto) {
  var limpio = String(texto || '').replace(/^```(json)?/i, '').replace(/```\s*$/, '').trim();
  var j;
  try { j = JSON.parse(limpio); } catch (e) { throw new Error('Gemini no devolvió respuestas válidas. Prueba otra vez.'); }
  var lista = (Array.isArray(j) ? j : (j && j.respuestas) || []).map(function (r) {
    return sinTelefonos(String(r || '').replace(/\*\*/g, '').trim()).slice(0, 600);
  }).filter(Boolean).slice(0, 3);
  if (!lista.length) throw new Error('Gemini no devolvió respuestas. Prueba otra vez.');
  return lista;
}

function palabrasClave(texto) {
  var vacias = { para: 1, pero: 1, como: 1, esto: 1, esta: 1, tengo: 1, tiene: 1, sobre: 1, porque: 1, ahora: 1 };
  return normalizar(texto).replace(/[^a-z0-9ñ\s]/g, ' ').split(/\s+/).filter(function (w) {
    return w.length >= 4 && !vacias[w];
  });
}

/** Respuestas guardadas cuya objeción se parece a lo que dijo el prospecto. */
function objecionesParecidas(guardadas, texto) {
  var q = palabrasClave(texto);
  if (!q.length) return [];
  return guardadas.map(function (g) {
    var suyas = palabrasClave(g.objecion);
    var n = q.filter(function (w) {
      return suyas.some(function (x) { return x === w || (w.length >= 5 && x.indexOf(w.slice(0, 5)) === 0); });
    }).length;
    return { g: g, n: n };
  }).filter(function (x) { return x.n > 0; })
    .sort(function (a, b) { return b.n - a.n || b.g.veces - a.g.veces; })
    .slice(0, 5).map(function (x) { return x.g; });
}

// --- Acceso a la hoja ---------------------------------------------------------------

function marcasRecompra() {
  try { return JSON.parse(PropertiesService.getScriptProperties().getProperty('RECOMPRAS') || '{}'); } catch (e) { return {}; }
}

function citasConfirmadas() {
  try { return JSON.parse(PropertiesService.getScriptProperties().getProperty('CITAS_CONFIRMADAS') || '{}'); } catch (e) { return {}; }
}

/** Recompras para la pantalla Hoy, con el teléfono del contacto si está en la hoja. */
function recomprasHoy(hoy, contactos) {
  var config = leerConfig();
  var lista = recomprasPendientes(leerVentas(), hoy, valorNumero(config['Días para recompra']) || 25, marcasRecompra());
  var porSno = {};
  if (lista.some(function (x) { return x.sno; })) contactos.forEach(function (c) { porSno[c.sno] = c; });
  return lista.map(function (x) {
    var c = x.sno ? porSno[x.sno] : null;
    x.telefono = c ? c.telefono : '';
    x.fila = c ? c.fila : 0;
    x.mensaje = rellenarMensaje(config['Mensaje de recompra'], {
      nombre: primerNombre(x.nombre) || x.nombre, producto: x.producto || 'tu producto'
    });
    return x;
  });
}

/** Marca una recompra: "listo" (ya compró o no quiere) o "posponer" (5 días). */
function accionRecompra(d) {
  var clave = String(d.clave || '');
  var ultima = String(d.ultima || '');
  if (!clave || !/^\d{4}-\d{2}-\d{2}$/.test(ultima)) throw new Error('Falta el cliente');
  var marcas = marcasRecompra();
  var hoy = hoyISO();
  marcas[clave] = d.accion === 'listo' ? { ultima: ultima, listo: true }
    : { ultima: ultima, hasta: sumarDias(hoy, Math.min(Math.max(Number(d.dias) || 5, 1), 60)) };
  // Las marcas de hace más de un año ya no sirven.
  Object.keys(marcas).forEach(function (k) { if (marcas[k].ultima < sumarDias(hoy, -400)) delete marcas[k]; });
  PropertiesService.getScriptProperties().setProperty('RECOMPRAS', JSON.stringify(marcas));
  return { ok: true };
}

/** Marca que el prospecto confirmó la cita (y lo anota en sus notas). */
function accionConfirmarCita(d) {
  var c = buscarContacto(d.sno, d.fila);
  if (!c) throw new Error('No se encontró el contacto');
  if (!c.cita) throw new Error(c.nombre + ' no tiene una cita agendada');
  var hoy = hoyISO();
  var confirmadas = citasConfirmadas();
  confirmadas[c.sno] = c.cita;
  Object.keys(confirmadas).forEach(function (k) { if (String(confirmadas[k]).slice(0, 10) < hoy) delete confirmadas[k]; });
  PropertiesService.getScriptProperties().setProperty('CITAS_CONFIRMADAS', JSON.stringify(confirmadas));
  var linea = ddmm(hoy) + ' Confirmó la cita del ' + etiquetaCita(c.cita);
  var cambios = { notas: c.notas ? c.notas + '\n' + linea : linea };
  escribirCambios(c.fila, cambios);
  var actualizado = conCambios(c, cambios);
  actualizarCache(actualizado);
  var o = paraApp(actualizado, mensajesPorSegmento());
  o.citaConfirmada = true;
  return { contacto: o };
}

function accionCompetencia(d) {
  var hoy = hoyISO();
  var mes = /^\d{4}-\d{2}$/.test(String(d.mes || '')) ? d.mes : hoy.slice(0, 7);
  var socios = leerSocios();
  return {
    mes: mes, hoy: hoy,
    socios: tablaCompetencia(socios, leerSegSocios(), leerProdSocios(), mes)
  };
}

function requisitosRango(config) {
  return {
    personal: valorNumero(config['Puntos personales para el siguiente rango']),
    grupo: valorNumero(config['Puntos de grupo para el siguiente rango']),
    activos: valorNumero(config['Socios activos para el siguiente rango']),
    umbral: valorNumero(config['Puntos para contar un socio activo'])
  };
}

function accionPlanRango() {
  var hoy = hoyISO();
  var mes = hoy.slice(0, 7);
  var config = leerConfig();
  var socios = leerSocios();
  var prod = leerProdSocios();
  var ids = {};
  socios.forEach(function (s) { ids[s.id] = true; });
  var mios = prod.filter(function (p) { return p.socioId === ID_YO; });
  var lista = socios.map(function (s) {
    return { id: s.id, nombre: s.nombre, directo: !s.socioDe || !ids[s.socioDe],
      puntos: resumenProduccion(prod.filter(function (p) { return p.socioId === s.id; }), mes).puntos };
  });
  var req = requisitosRango(config);
  var personal = resumenProduccion(mios, mes).puntos;
  return {
    hoy: hoy, mes: mes, rango: String(config['Siguiente rango'] || ''), requisitos: req,
    plan: planRango(req, personal, lista, hoy),
    misPuntos: mios.filter(function (p) { return p.fecha.slice(0, 7) === mes; })
      .sort(function (a, b) { return a.fecha < b.fecha ? 1 : -1; })
      .map(function (p) { return { fecha: p.fecha, cantidad: p.cantidad, notas: p.notas }; })
  };
}

/** Registra tus propios puntos (para el plan de rango). */
function accionMisPuntos(d) {
  var puntos = valorNumero(d.puntos);
  if (!(puntos > 0)) throw new Error('Escribe los puntos');
  var hoy = hoyISO();
  var fecha = /^\d{4}-\d{2}-\d{2}$/.test(String(d.fecha || '')) && d.fecha <= hoy ? d.fecha : hoy;
  hojaProdSocios().appendRow([aFechaHoja(fecha), ID_YO, 'Yo', 'Puntos', puntos, 0, String(d.nota || '').slice(0, 300)]);
  return { ok: true };
}

function hojaObjeciones() { return crearHoja(HOJA_OBJECIONES, ENCABEZADO_OBJECIONES, '#f4cccc'); }

function leerObjeciones() {
  return filasDe(libro().getSheetByName(HOJA_OBJECIONES), ENCABEZADO_OBJECIONES.length).map(function (r, i) {
    return { fila: i + 2, objecion: String(r[0]).trim(), respuesta: String(r[1]).trim(), veces: valorNumero(r[2]),
      creada: aISO(r[3]) };
  }).filter(function (o) { return o.objecion && o.respuesta; });
}

function accionObjeciones() {
  return leerObjeciones().sort(function (a, b) { return b.veces - a.veces || (a.creada < b.creada ? 1 : -1); }).slice(0, 300);
}

/** Lo que dijo el prospecto → 3 respuestas de Gemini y las guardadas parecidas. */
function accionResponderObjecion(d) {
  var texto = String(d.texto || '').trim();
  if (!texto) throw new Error('Escribe o dicta lo que te dijo');
  var parecidas = objecionesParecidas(leerObjeciones(), texto);
  if (!PropertiesService.getScriptProperties().getProperty('GEMINI_API_KEY')) {
    if (parecidas.length) return { respuestas: [], parecidas: parecidas, aviso: 'Sin clave de Gemini: estas son tus respuestas guardadas.' };
    throw new Error('Falta la clave de Gemini: en la hoja usa Mi Red App → 2. Guardar clave de Gemini.');
  }
  var c = d.sno ? buscarContacto(d.sno, d.fila) : null;
  var respuesta = llamarGemini(promptObjecion(texto, c), { temperature: 0.7, json: true });
  if (!respuesta) throw new Error(mensajeGemini());
  return { respuestas: leerObjecion(respuesta), parecidas: parecidas };
}

/** Guarda una respuesta que sirvió (si ya estaba, suma una vez más). */
function accionGuardarObjecion(d) {
  var objecion = String(d.objecion || '').trim().slice(0, 300);
  var respuesta = String(d.respuesta || '').trim().slice(0, 800);
  if (!objecion || !respuesta) throw new Error('Falta la objeción o la respuesta');
  var h = hojaObjeciones();
  var ya = leerObjeciones().filter(function (o) {
    return normalizar(o.objecion) === normalizar(objecion) && normalizar(o.respuesta) === normalizar(respuesta);
  })[0];
  if (ya) {
    h.getRange(ya.fila, 3).setValue(ya.veces + 1);
    return { ok: true, veces: ya.veces + 1 };
  }
  h.appendRow([objecion, respuesta, 1, aFechaHoja(hoyISO())]);
  return { ok: true, veces: 1 };
}

function accionUsarObjecion(d) {
  var o = leerObjeciones().filter(function (x) { return x.fila === Number(d.fila); })[0];
  if (!o) throw new Error('No se encontró la respuesta');
  hojaObjeciones().getRange(o.fila, 3).setValue(o.veces + 1);
  return { ok: true, veces: o.veces + 1 };
}

// ---------------------------------------------------------------------------
// Referidos, seguimiento de la venta, testimonios, inventario, viaje,
// segmentos y socios quietos
// ---------------------------------------------------------------------------

var HOJA_TESTIMONIOS = 'Testimonios';
var ENCABEZADO_TESTIMONIOS = ['ID', 'Quién', 'Beneficio', 'Para quién (segmento)', 'Testimonio', 'Enlace (foto o video)',
  'Veces enviado', 'Creado'];
var HOJA_INVENTARIO = 'Inventario';
var ENCABEZADO_INVENTARIO = ['Producto', 'Cantidad', 'Avisar cuando queden', 'Actualizado'];
var ESTADOS_CONTESTARON = ['Respondió', 'Interesado', 'Agendado', 'Inscrito', 'No interesado'];
var ESTADOS_INTERES = ['Interesado', 'Agendado', 'Inscrito'];

// --- Lógica pura ---------------------------------------------------------------

/**
 * Clientes cuya última venta (de los tipos dados) fue hace entre "desde" y
 * "hasta" días y que aún no se marcaron. marcas = {clave|fecha: true}.
 */
function clientesPorAvisar(ventas, hoy, desde, hasta, tipos, marcas) {
  var ultimas = {};
  ventas.forEach(function (v) {
    if (tipos.indexOf(v.tipo) < 0 || !(v.sno || String(v.nombre || '').trim())) return;
    var k = claveCliente(v);
    if (!ultimas[k] || v.fecha > ultimas[k].fecha || (v.fecha === ultimas[k].fecha && v.fila > ultimas[k].fila)) ultimas[k] = v;
  });
  return Object.keys(ultimas).map(function (k) {
    var v = ultimas[k];
    return { clave: k + '|' + v.fecha, sno: v.sno, nombre: String(v.nombre).trim(), producto: v.producto,
      tipo: v.tipo, fecha: v.fecha, dias: diasEntre(v.fecha, hoy) };
  }).filter(function (x) {
    return x.dias >= desde && x.dias <= hasta && !(marcas || {})[x.clave];
  }).sort(function (a, b) { return b.dias - a.dias; }).slice(0, 30);
}

/** Quién te trae más referidos (columna "Referido por (SNo)"). */
function rankingReferidos(contactos) {
  var porSno = {};
  contactos.forEach(function (c) { porSno[c.sno] = c; });
  var r = {};
  contactos.forEach(function (c) {
    var s = String(c.referidoPor || '').trim();
    if (!s) return;
    var x = r[s] = r[s] || { sno: s, nombre: porSno[s] ? porSno[s].nombre : 'SNo ' + s, total: 0, interesados: 0, inscritos: 0 };
    x.total++;
    if (ESTADOS_INTERES.indexOf(c.estado) >= 0) x.interesados++;
    if (c.estado === 'Inscrito') x.inscritos++;
  });
  return Object.keys(r).map(function (k) { return r[k]; })
    .sort(function (a, b) { return b.total - a.total || b.inscritos - a.inscritos || (a.nombre < b.nombre ? -1 : 1); });
}

/** Testimonios que mejor encajan con un contacto (por segmento y palabras). */
function sugerirTestimonios(testimonios, c) {
  var seg = normalizar(c.segmento || '').trim();
  var palabras = palabrasClave([c.segmento, c.etiquetas, String(c.notas || '').slice(-600)].join(' '));
  var puntaje = function (t) {
    var n = 0;
    var para = normalizar(t.para || '').trim();
    if (seg && para && (para === seg || para.indexOf(seg) >= 0 || seg.indexOf(para) >= 0)) n += 3;
    var suyas = palabrasClave([t.para, t.beneficio, t.texto].join(' '));
    var ben = palabrasClave(t.beneficio);
    palabras.forEach(function (w) {
      if (suyas.indexOf(w) >= 0) n += 1;
      if (ben.indexOf(w) >= 0) n += 1;
    });
    return n;
  };
  var conPuntaje = testimonios.map(function (t) { return { t: t, n: puntaje(t) }; });
  var buenos = conPuntaje.filter(function (x) { return x.n > 0; });
  var lista = buenos.length ? buenos : conPuntaje;
  return lista.sort(function (a, b) { return b.n - a.n || b.t.veces - a.t.veces; })
    .slice(0, 3).map(function (x) { return x.t; });
}

/** El producto del inventario que corresponde al nombre vendido (o null). */
function productoDeInventario(items, producto) {
  var q = normalizar(producto || '').replace(/\s+/g, ' ').trim();
  if (!q) return null;
  var exacto = items.filter(function (i) { return normalizar(i.producto).replace(/\s+/g, ' ').trim() === q; })[0];
  if (exacto) return exacto;
  var parecidos = items.filter(function (i) {
    var n = normalizar(i.producto).replace(/\s+/g, ' ').trim();
    return n && (q.indexOf(n) >= 0 || n.indexOf(q) >= 0);
  }).sort(function (a, b) { return b.producto.length - a.producto.length; });
  return parecidos[0] || null;
}

/** Contestan, se interesan y se inscriben por segmento. */
function embudoPorSegmento(contactos) {
  var r = {};
  contactos.forEach(function (c) {
    if (c.descartado) return;
    var nombre = String(c.segmento || '').trim() || 'Sin segmento';
    var x = r[nombre] = r[nombre] || { segmento: nombre, total: 0, contactados: 0, contestaron: 0, interesados: 0, inscritos: 0 };
    x.total++;
    var contactado = (Number(c.llamadas) || 0) + (Number(c.whatsapps) || 0) > 0 || !!c.ultimoContacto;
    if (!contactado) return;
    x.contactados++;
    if (c.fechaContesto || ESTADOS_CONTESTARON.indexOf(c.estado) >= 0) x.contestaron++;
    if (ESTADOS_INTERES.indexOf(c.estado) >= 0) x.interesados++;
    if (c.estado === 'Inscrito') x.inscritos++;
  });
  var tasa = function (a, b) { return b > 0 ? Math.round(a / b * 100) : 0; };
  return Object.keys(r).map(function (k) {
    var x = r[k];
    x.tasaContesto = tasa(x.contestaron, x.contactados);
    x.tasaInteres = tasa(x.interesados, x.contactados);
    x.tasaInscrito = tasa(x.inscritos, x.contactados);
    x.pocosDatos = x.contactados < 10;
    return x;
  }).sort(function (a, b) {
    return (a.pocosDatos ? 1 : 0) - (b.pocosDatos ? 1 : 0) || b.tasaInscrito - a.tasaInscrito ||
      b.tasaInteres - a.tasaInteres || b.contactados - a.contactados;
  });
}

/** Ciudades con cuántos contactos hay en cada una. */
function ciudadesDe(contactos) {
  var r = {};
  contactos.forEach(function (c) {
    if (c.descartado) return;
    var original = String(c.ciudad || '').replace(/\s+/g, ' ').trim();
    var k = normalizar(original).trim();
    if (!k) return;
    var x = r[k] = r[k] || { ciudad: original, total: 0, nombres: {} };
    x.total++;
    x.nombres[original] = (x.nombres[original] || 0) + 1;
  });
  return Object.keys(r).map(function (k) {
    var x = r[k];
    var mejor = Object.keys(x.nombres).sort(function (a, b) { return x.nombres[b] - x.nombres[a]; })[0];
    return { ciudad: mejor, total: x.total };
  }).sort(function (a, b) { return b.total - a.total || (a.ciudad < b.ciudad ? -1 : 1); });
}

var ORDEN_VIAJE = { 'Agendado': 0, 'Interesado': 1, 'Inscrito': 2, 'Respondió': 3, 'Pendiente': 4 };

/** Contactos de una ciudad para aprovechar un viaje, los más prometedores primero. */
function contactosDeViaje(contactos, ciudad) {
  var q = normalizar(ciudad || '').replace(/\s+/g, ' ').trim();
  if (!q) return [];
  return contactos.filter(function (c) {
    var n = normalizar(c.ciudad || '').replace(/\s+/g, ' ').trim();
    return n && (n === q || n.indexOf(q) === 0) && !c.descartado && !c.numeroEquivocado && c.estado !== 'No interesado';
  }).sort(function (a, b) {
    var oa = ORDEN_VIAJE[a.estado] !== undefined ? ORDEN_VIAJE[a.estado] : 5;
    var ob = ORDEN_VIAJE[b.estado] !== undefined ? ORDEN_VIAJE[b.estado] : 5;
    var pa = a.prioridad === '' || a.prioridad === undefined ? 9999 : Number(a.prioridad);
    var pb = b.prioridad === '' || b.prioridad === undefined ? 9999 : Number(b.prioridad);
    return oa - ob || pa - pb || (a.nombre < b.nombre ? -1 : 1);
  });
}

/**
 * Socios sin producción ni seguimientos hace "dias" días o más, y los que
 * volvieron a moverse después de que les escribiste. escritos = {id: fecha}.
 */
function sociosQuietos(socios, seguimientos, produccion, hoy, dias, escritos) {
  var quietos = [];
  var volvieron = [];
  socios.forEach(function (s) {
    var fechas = produccion.filter(function (p) { return p.socioId === s.id; }).map(function (p) { return p.fecha; })
      .concat(seguimientos.filter(function (f) { return f.socioId === s.id; }).map(function (f) { return f.actualizado || f.creado; }))
      .filter(Boolean).sort();
    var ultima = fechas.length ? fechas[fechas.length - 1] : '';
    var desde = ultima || s.inicio || '';
    var escrito = (escritos || {})[s.id] || '';
    if (escrito && ultima && ultima >= escrito) {
      if (diasEntre(escrito, hoy) <= 30) volvieron.push({ id: s.id, nombre: s.nombre, escrito: escrito, ultimaActividad: ultima });
      return;
    }
    if (!desde) return;
    var quieto = diasEntre(desde, hoy);
    if (quieto >= dias) {
      quietos.push({ id: s.id, nombre: s.nombre, telefono: s.telefono, diasQuieto: quieto, ultimaActividad: ultima,
        escrito: escrito });
    }
  });
  quietos.sort(function (a, b) { return (a.escrito ? 1 : 0) - (b.escrito ? 1 : 0) || b.diasQuieto - a.diasQuieto; });
  return { quietos: quietos, volvieron: volvieron };
}

function promptReactivar(s, dias, meta) {
  return 'Eres un líder de network marketing (Gano Excel) en Colombia. Escribe un WhatsApp corto (máximo 4 frases), ' +
    'cálido y sin presión para un socio de tu equipo que lleva ' + dias + ' días sin moverse. Que se sienta ' +
    'acompañado, no regañado: pregúntale cómo está, recuérdale por qué empezó y propón algo concreto y fácil ' +
    '(una llamada de 15 minutos, una meta pequeña esta semana o venir al próximo evento). No prometas ingresos. ' +
    'Responde solo el mensaje, sin comillas.\nPrimer nombre: ' + primerNombre(s.nombre) +
    (s.rango ? '\nRango: ' + s.rango : '') + (meta > 0 ? '\nSu meta del mes: ' + meta + ' puntos' : '');
}

// --- Acceso a la hoja ---------------------------------------------------------------

function propiedadJSON(nombre) {
  try { return JSON.parse(PropertiesService.getScriptProperties().getProperty(nombre) || '{}'); } catch (e) { return {}; }
}

function guardarPropiedadJSON(nombre, valor) {
  PropertiesService.getScriptProperties().setProperty(nombre, JSON.stringify(valor));
}

/** Clientes por avisar (seguimiento de venta o pedir referidos) con su teléfono y mensaje. */
function avisosDeClientes(hoy, contactos, ventas) {
  var config = leerConfig();
  var porSno = {};
  contactos.forEach(function (c) { porSno[c.sno] = c; });
  var completar = function (lista, plantilla) {
    return lista.map(function (x) {
      var c = x.sno ? porSno[x.sno] : null;
      x.telefono = c ? c.telefono : '';
      x.fila = c ? c.fila : 0;
      x.mensaje = rellenarMensaje(plantilla, {
        nombre: primerNombre(x.nombre) || x.nombre, producto: x.producto || (x.tipo === 'Inscripción' ? 'el negocio' : 'el producto')
      });
      return x;
    });
  };
  var diasRef = Math.max(1, valorNumero(config['Días para pedir referidos']) || 7);
  return {
    postVenta: completar(clientesPorAvisar(ventas, hoy, 3, 10, ['Venta'], propiedadJSON('POSTVENTA')),
      config['Mensaje de seguimiento de venta']),
    pedirReferidos: completar(clientesPorAvisar(ventas, hoy, diasRef, diasRef + 23, ['Venta', 'Inscripción'],
      propiedadJSON('PEDIR_REFERIDOS')), config['Mensaje para pedir referidos'])
  };
}

/**
 * Marca un cliente de "¿Cómo le fue?" o "Pide referidos". resultado: 'bien',
 * 'mal' o 'listo'; con contacto en la hoja, queda anotado en sus notas.
 */
function accionMarcarCliente(d) {
  var lista = d.lista === 'referidos' ? 'PEDIR_REFERIDOS' : d.lista === 'postventa' ? 'POSTVENTA' : '';
  var clave = String(d.clave || '');
  if (!lista || !clave) throw new Error('Falta el cliente');
  var marcas = propiedadJSON(lista);
  var hoy = hoyISO();
  marcas[clave] = true;
  Object.keys(marcas).forEach(function (k) {
    var f = k.split('|').pop();
    if (/^\d{4}-\d{2}-\d{2}$/.test(f) && f < sumarDias(hoy, -120)) delete marcas[k];
  });
  guardarPropiedadJSON(lista, marcas);
  var c = d.sno ? buscarContacto(d.sno, d.fila) : null;
  var linea = '';
  if (d.lista === 'postventa' && d.resultado === 'bien') linea = 'Le fue bien con ' + (d.producto || 'el producto');
  if (d.lista === 'postventa' && d.resultado === 'mal') linea = 'No le fue bien con ' + (d.producto || 'el producto');
  if (d.lista === 'referidos' && d.resultado === 'pedido') linea = 'Se le pidieron referidos';
  if (linea && d.nota) linea += ': ' + String(d.nota).slice(0, 300);
  if (c && linea) {
    var l = ddmm(hoy) + ' ' + linea;
    return { contacto: guardarEnContacto(c, { notas: c.notas ? c.notas + '\n' + l : l }).contacto };
  }
  return { ok: true };
}

/** Agrega varios referidos de un contacto (o de un cliente sin ficha). */
function accionAgregarReferidos(d) {
  var c = d.sno ? buscarContacto(d.sno, d.fila) : null;
  var quien = c ? c.nombre : String(d.nombre || '').trim();
  var agregados = [];
  var errores = [];
  (d.personas || []).slice(0, 30).forEach(function (p) {
    var nombre = String(p.nombre || '').replace(/\s+/g, ' ').trim();
    if (!nombre) return;
    try {
      var r = accionAgregar({
        nombre: nombre, telefono: p.telefono, segmento: 'Referido', ciudad: p.ciudad || (c ? c.ciudad : ''),
        notas: quien ? ddmm(hoyISO()) + ' Referido por ' + quien : '', referidoPor: c ? c.sno : '',
        alBloqueDeHoy: !!d.alBloqueDeHoy
      });
      agregados.push(r.contacto);
    } catch (e) {
      errores.push(nombre + ': ' + (e && e.message ? e.message : e));
    }
  });
  if (c && agregados.length) {
    var l = ddmm(hoyISO()) + ' Dio ' + agregados.length + (agregados.length === 1 ? ' referido: ' : ' referidos: ') +
      agregados.map(function (x) { return x.nombre; }).join(', ');
    guardarEnContacto(c, { notas: c.notas ? c.notas + '\n' + l : l });
  }
  return { agregados: agregados, errores: errores };
}

function accionReferidos() {
  var contactos = contactosRapidos();
  var referidos = contactos.filter(function (c) { return c.referidoPor; });
  return {
    ranking: rankingReferidos(contactos).slice(0, 50),
    total: referidos.length,
    inscritos: referidos.filter(function (c) { return c.estado === 'Inscrito'; }).length
  };
}

function hojaTestimonios() { return crearHoja(HOJA_TESTIMONIOS, ENCABEZADO_TESTIMONIOS, '#d9ead3'); }

function leerTestimonios() {
  return filasDe(libro().getSheetByName(HOJA_TESTIMONIOS), ENCABEZADO_TESTIMONIOS.length).map(function (r, i) {
    return { fila: i + 2, id: String(r[0]), quien: String(r[1]).trim(), beneficio: String(r[2]).trim(),
      para: String(r[3]).trim(), texto: String(r[4]).trim(), enlace: String(r[5]).trim(), veces: valorNumero(r[6]),
      creado: aISO(r[7]) };
  }).filter(function (t) { return t.id && (t.texto || t.enlace); });
}

function testimonioParaApp(t) {
  return { id: t.id, quien: t.quien, beneficio: t.beneficio, para: t.para, texto: t.texto, enlace: t.enlace, veces: t.veces };
}

function accionTestimonios() {
  return leerTestimonios().sort(function (a, b) { return b.veces - a.veces || (a.creado < b.creado ? 1 : -1); })
    .map(testimonioParaApp);
}

function accionGuardarTestimonio(d) {
  var texto = String(d.texto || '').trim().slice(0, 1500);
  var enlace = String(d.enlace || '').trim().slice(0, 500);
  if (!texto && !enlace) throw new Error('Escribe el testimonio o pega el enlace');
  if (enlace && !/^https?:\/\//i.test(enlace)) throw new Error('El enlace debe empezar por http:// o https://');
  var fila = [String(d.quien || '').trim().slice(0, 80), String(d.beneficio || '').trim().slice(0, 120),
    String(d.para || '').trim().slice(0, 80), texto, enlace];
  var h = hojaTestimonios();
  if (d.id) {
    var t = leerTestimonios().filter(function (x) { return x.id === String(d.id); })[0];
    if (!t) throw new Error('No se encontró el testimonio');
    h.getRange(t.fila, 2, 1, fila.length).setValues([fila]);
    return { id: t.id };
  }
  var id = nuevoId('T');
  h.appendRow([id].concat(fila).concat([0, aFechaHoja(hoyISO())]));
  return { id: id };
}

function accionBorrarTestimonio(d) {
  var t = leerTestimonios().filter(function (x) { return x.id === String(d.id); })[0];
  if (!t) throw new Error('No se encontró el testimonio');
  hojaTestimonios().deleteRow(t.fila);
  return { ok: true };
}

function accionSugerirTestimonios(d) {
  var c = d.sno ? buscarContacto(d.sno, d.fila) : null;
  var todos = leerTestimonios();
  return { sugeridos: (c ? sugerirTestimonios(todos, c) : todos.slice(0, 3)).map(testimonioParaApp), total: todos.length };
}

function accionUsarTestimonio(d) {
  var t = leerTestimonios().filter(function (x) { return x.id === String(d.id); })[0];
  if (!t) throw new Error('No se encontró el testimonio');
  hojaTestimonios().getRange(t.fila, 7).setValue(t.veces + 1);
  var c = d.sno ? buscarContacto(d.sno, d.fila) : null;
  if (c) {
    var l = ddmm(hoyISO()) + ' Testimonio enviado' + (t.quien ? ' (' + t.quien + ')' : '');
    guardarEnContacto(c, { notas: c.notas ? c.notas + '\n' + l : l });
  }
  return { ok: true };
}

function hojaInventario() { return crearHoja(HOJA_INVENTARIO, ENCABEZADO_INVENTARIO, '#fff2cc'); }

function leerInventario() {
  return filasDe(libro().getSheetByName(HOJA_INVENTARIO), ENCABEZADO_INVENTARIO.length).map(function (r, i) {
    return { fila: i + 2, producto: String(r[0]).trim(), cantidad: valorNumero(r[1]), minimo: valorNumero(r[2]),
      actualizado: aISO(r[3]) };
  }).filter(function (x) { return x.producto; });
}

function inventarioBajo() {
  return leerInventario().filter(function (x) { return x.cantidad <= x.minimo; })
    .map(function (x) { return { producto: x.producto, cantidad: x.cantidad, minimo: x.minimo }; });
}

function accionInventario() {
  var items = leerInventario();
  var ya = {};
  items.forEach(function (x) { ya[normalizar(x.producto).trim()] = true; });
  var catalogo = [];
  try {
    catalogo = accionCatalogo().filter(function (p) { return p.activo && !ya[normalizar(p.producto).trim()]; })
      .map(function (p) { return p.producto; });
  } catch (e) { catalogo = []; }
  return {
    items: items.map(function (x) {
      return { producto: x.producto, cantidad: x.cantidad, minimo: x.minimo, actualizado: x.actualizado, bajo: x.cantidad <= x.minimo };
    }).sort(function (a, b) { return (b.bajo ? 1 : 0) - (a.bajo ? 1 : 0) || (a.producto < b.producto ? -1 : 1); }),
    sugeridos: catalogo
  };
}

/** Suma o resta unidades (cambio) o fija la cantidad o el mínimo de un producto. */
function accionAjustarInventario(d) {
  var producto = String(d.producto || '').replace(/\s+/g, ' ').trim().slice(0, 120);
  if (!producto) throw new Error('Falta el producto');
  var h = hojaInventario();
  var hoy = hoyISO();
  var x = leerInventario().filter(function (i) { return normalizar(i.producto).trim() === normalizar(producto).trim(); })[0];
  var cantidad = x ? x.cantidad : 0;
  var minimo = x ? x.minimo : 2;
  if (d.cantidad !== undefined && d.cantidad !== null && d.cantidad !== '') cantidad = Math.max(0, valorNumero(d.cantidad));
  if (d.cambio) cantidad = Math.max(0, cantidad + valorNumero(d.cambio));
  if (d.minimo !== undefined && d.minimo !== null && d.minimo !== '') minimo = Math.max(0, valorNumero(d.minimo));
  if (x) h.getRange(x.fila, 2, 1, 3).setValues([[cantidad, minimo, aFechaHoja(hoy)]]);
  else h.appendRow([producto, cantidad, minimo, aFechaHoja(hoy)]);
  return { producto: x ? x.producto : producto, cantidad: cantidad, minimo: minimo, bajo: cantidad <= minimo };
}

function accionBorrarInventario(d) {
  var x = leerInventario().filter(function (i) { return normalizar(i.producto).trim() === normalizar(d.producto || '').trim(); })[0];
  if (!x) throw new Error('No se encontró el producto');
  hojaInventario().deleteRow(x.fila);
  return { ok: true };
}

/** Descuenta una venta del inventario (si el producto está en él). */
function descontarVenta(producto, unidades) {
  var x = productoDeInventario(leerInventario(), producto);
  if (!x) return null;
  return accionAjustarInventario({ producto: x.producto, cambio: -Math.max(1, Number(unidades) || 1) });
}

function accionCiudades() { return ciudadesDe(contactosRapidos()).slice(0, 200); }

function accionViaje(d) {
  var mensajes = mensajesPorSegmento();
  var lista = contactosDeViaje(contactosRapidos(), d.ciudad);
  return { ciudad: String(d.ciudad || ''), total: lista.length,
    contactos: lista.slice(0, 200).map(function (c) { return paraApp(c, mensajes); }) };
}

function accionSegmentos() {
  return { segmentos: embudoPorSegmento(contactosRapidos()) };
}

/** Cuántos socios quietos hay (para el aviso de Hoy); sin socios no lee nada más. */
function accionSociosQuietosCuenta() {
  var socios = leerSocios();
  if (!socios.length) return 0;
  return sociosQuietos(socios, leerSegSocios(), leerProdSocios(), hoyISO(), diasParaReactivar(),
    propiedadJSON('REACTIVAR')).quietos.filter(function (q) { return !q.escrito; }).length;
}

function diasParaReactivar() { return Math.max(7, valorNumero(leerConfig()['Días para reactivar socios']) || 30); }

function accionSociosQuietos() {
  var r = sociosQuietos(leerSocios(), leerSegSocios(), leerProdSocios(), hoyISO(), diasParaReactivar(),
    propiedadJSON('REACTIVAR'));
  r.dias = diasParaReactivar();
  return r;
}

/** Marca que le escribiste a un socio quieto (para saber si vuelve a moverse). */
function accionEscribiSocio(d) {
  var s = buscarSocioPorId(d.id);
  var marcas = propiedadJSON('REACTIVAR');
  marcas[s.id] = hoyISO();
  guardarPropiedadJSON('REACTIVAR', marcas);
  return { ok: true };
}

/** Mensaje de Gemini para reactivar a un socio (sin teléfonos). */
function accionMensajeReactivar(d) {
  var s = buscarSocioPorId(d.id);
  var r = sociosQuietos([s], leerSegSocios(), leerProdSocios(), hoyISO(), 0, {});
  var dias = r.quietos.length ? r.quietos[0].diasQuieto : diasParaReactivar();
  var plantilla = 'Hola ' + primerNombre(s.nombre) + ' 😊 ¿Cómo estás? Hace rato no hablamos y me acordé de ti. ' +
    '¿Tienes 15 minutos esta semana para una llamada y ver cómo te puedo ayudar?';
  if (!PropertiesService.getScriptProperties().getProperty('GEMINI_API_KEY')) return { mensaje: plantilla, gemini: false };
  try {
    var texto = llamarGemini(promptReactivar(s, dias, s.meta), { temperature: 0.8 });
    texto = sinTelefonos(String(texto || '').replace(/\*\*/g, '').replace(/^"|"$/g, '').trim());
    return texto ? { mensaje: texto, gemini: true } : { mensaje: plantilla, gemini: false };
  } catch (e) {
    return { mensaje: plantilla, gemini: false, aviso: String(e && e.message ? e.message : e) };
  }
}

// ---------------------------------------------------------------------------
// Próximas acciones con fecha
// ---------------------------------------------------------------------------

var HOJA_ACCIONES = 'Acciones';
var ENCABEZADO_ACCIONES = ['ID', 'Fecha', 'Hora', 'Acción', 'SNo', 'Contacto', 'Hecha (Sí/No)', 'Creada', 'Hecha el'];

/** Hora 'HH:mm' válida o ''. */
function horaValida(h) {
  var m = String(h || '').trim().match(/^(\d{1,2}):(\d{2})$/);
  if (!m || Number(m[1]) > 23 || Number(m[2]) > 59) return '';
  return (m[1].length === 1 ? '0' : '') + m[1] + ':' + m[2];
}

/** Pendientes hasta "hasta" (incluidas las atrasadas), por fecha y hora. */
function accionesPendientes(acciones, hasta) {
  return acciones.filter(function (a) { return !a.hecha && a.fecha && (!hasta || a.fecha <= hasta); })
    .sort(function (a, b) {
      return a.fecha < b.fecha ? -1 : a.fecha > b.fecha ? 1 : (a.hora || '99:99') < (b.hora || '99:99') ? -1 :
        (a.hora || '99:99') > (b.hora || '99:99') ? 1 : (a.creada < b.creada ? -1 : 1);
    });
}

function hojaAcciones() { return crearHoja(HOJA_ACCIONES, ENCABEZADO_ACCIONES, '#cfe2f3'); }

function aHora(v) {
  if (v instanceof Date) return Utilities.formatDate(v, zona(), 'HH:mm');
  return horaValida(v);
}

function leerAcciones() {
  return filasDe(libro().getSheetByName(HOJA_ACCIONES), ENCABEZADO_ACCIONES.length).map(function (r, i) {
    return { fila: i + 2, id: String(r[0]), fecha: aISO(r[1]), hora: aHora(r[2]), texto: String(r[3]).trim(),
      sno: String(r[4]).trim(), contacto: String(r[5]).trim(),
      hecha: String(r[6]).trim().toLowerCase() === 'sí' || String(r[6]).trim().toLowerCase() === 'si',
      creada: aISO(r[7]), hechaEl: aISO(r[8]) };
  }).filter(function (a) { return a.id && a.texto; });
}

function accionParaApp(a, porSno) {
  var c = a.sno && porSno ? porSno[a.sno] : null;
  return { id: a.id, fecha: a.fecha, hora: a.hora, texto: a.texto, sno: a.sno, contacto: c ? c.nombre : a.contacto,
    fila: c ? c.fila : 0, telefono: c ? c.telefono : '', hecha: a.hecha, hechaEl: a.hechaEl };
}

function indicePorSno(contactos) {
  var r = {};
  contactos.forEach(function (c) { r[c.sno] = c; });
  return r;
}

/** Acciones de hoy y atrasadas (para Hoy). */
function accionesDeHoy(hoy, contactos) {
  var porSno = indicePorSno(contactos);
  return accionesPendientes(leerAcciones(), hoy).slice(0, 40).map(function (a) { return accionParaApp(a, porSno); });
}

/** Todas las pendientes y las hechas de los últimos 14 días; con sno, solo las de ese contacto. */
function accionAcciones(d) {
  var hoy = hoyISO();
  var sno = String(d.sno || '');
  var todas = leerAcciones().filter(function (a) { return !sno || a.sno === sno; });
  var porSno = indicePorSno(contactosRapidos());
  return {
    pendientes: accionesPendientes(todas, '').slice(0, 300).map(function (a) { return accionParaApp(a, porSno); }),
    hechas: todas.filter(function (a) { return a.hecha && a.hechaEl && a.hechaEl >= sumarDias(hoy, -14); })
      .sort(function (a, b) { return a.hechaEl < b.hechaEl ? 1 : -1; }).slice(0, 50)
      .map(function (a) { return accionParaApp(a, porSno); })
  };
}

function buscarAccion(id) {
  var a = leerAcciones().filter(function (x) { return x.id === String(id); })[0];
  if (!a) throw new Error('No se encontró la acción');
  return a;
}

/** Crea o cambia una acción (texto, fecha 'aaaa-mm-dd', hora opcional, contacto opcional). */
function accionGuardarAccion(d) {
  var texto = String(d.texto || '').replace(/\s+/g, ' ').trim().slice(0, 200);
  var fecha = String(d.fecha || '');
  if (!texto) throw new Error('Escribe la acción');
  if (!/^\d{4}-\d{2}-\d{2}$/.test(fecha)) throw new Error('Elige la fecha');
  var hora = horaValida(d.hora);
  var h = hojaAcciones();
  if (d.id) {
    var a = buscarAccion(d.id);
    h.getRange(a.fila, 2, 1, 3).setValues([[aFechaHoja(fecha), hora, texto]]);
    h.getRange(a.fila, 3).setNumberFormat('@');
    return { accion: accionParaApp({ id: a.id, fecha: fecha, hora: hora, texto: texto, sno: a.sno, contacto: a.contacto,
      hecha: a.hecha, hechaEl: a.hechaEl }, indicePorSno(contactosRapidos())) };
  }
  var c = d.sno ? buscarContacto(d.sno, d.fila) : null;
  if (d.sno && !c) throw new Error('No se encontró el contacto');
  var id = nuevoId('A');
  h.appendRow([id, aFechaHoja(fecha), hora, texto, c ? c.sno : '', c ? c.nombre : '', 'No', aFechaHoja(hoyISO()), '']);
  h.getRange(h.getLastRow(), 3).setNumberFormat('@');
  var nueva = { id: id, fecha: fecha, hora: hora, texto: texto, sno: c ? c.sno : '', contacto: c ? c.nombre : '',
    hecha: false, hechaEl: '' };
  return { accion: accionParaApp(nueva, c ? indicePorSno([c]) : null) };
}

/** Marca una acción como hecha (o la vuelve a abrir); si es de un contacto, queda en sus notas. */
function accionHacerAccion(d) {
  var a = buscarAccion(d.id);
  var hecha = d.hecha !== false;
  var hoy = hoyISO();
  hojaAcciones().getRange(a.fila, 7, 1, 3).setValues([[hecha ? 'Sí' : 'No', aFechaHoja(a.creada || hoy), hecha ? aFechaHoja(hoy) : '']]);
  if (hecha && a.sno) {
    var c = buscarContacto(a.sno, d.fila);
    if (c) {
      var l = ddmm(hoy) + ' Hecho: ' + a.texto;
      guardarEnContacto(c, { notas: c.notas ? c.notas + '\n' + l : l });
    }
  }
  return { ok: true };
}

function accionBorrarAccion(d) {
  var a = buscarAccion(d.id);
  hojaAcciones().deleteRow(a.fila);
  return { ok: true };
}

// ---------------------------------------------------------------------------
// Instalación y menú
// ---------------------------------------------------------------------------

function onOpen() {
  SpreadsheetApp.getUi().createMenu('Mi Red App')
    .addItem('1. Configurar la hoja (una vez)', 'configurarHoja')
    .addItem('2. Guardar clave de Gemini', 'guardarClaveGemini')
    .addItem('3. Ver datos de conexión para la app', 'verConexion')
    .addSeparator()
    .addItem('Preparar el bloque de hoy', 'prepararDiaDesdeMenu')
    .addItem('Generar el registro de hoy', 'registrarHoyDesdeMenu')
    .addItem('Hacer copia de seguridad ahora', 'copiaDesdeMenu')
    .addItem('Actualizar el tablero', 'tableroDesdeMenu')
    .addItem('Enviarme el resumen semanal ahora', 'resumenSemanalDesdeMenu')
    .addToUi();
}

/**
 * Agrega las columnas y pestañas que usa la app, el estado "Número
 * equivocado" en el embudo y los activadores diarios. Se puede ejecutar
 * más de una vez: no borra ni cambia los datos existentes.
 */
function configurarHoja() {
  var h = asegurarHojaContactos();
  asegurarHojaMensajes();
  if (h.getMaxColumns() < TOTAL_COLUMNAS) {
    h.insertColumnsAfter(h.getMaxColumns(), TOTAL_COLUMNAS - h.getMaxColumns());
  }
  var encabezado = h.getRange(1, COL.bloque, 1, NUEVAS_COLUMNAS.length);
  encabezado.setValues([NUEVAS_COLUMNAS]).setFontWeight('bold').setBackground('#fff2cc');
  var filas = Math.max(h.getMaxRows() - 1, 1);
  h.getRange(2, COL.bloque, filas, 1).setNumberFormat('dd/mm/yyyy');
  h.getRange(2, COL.fechaContesto, filas, 1).setNumberFormat('dd/mm/yyyy');
  h.getRange(2, COL.cumple, filas, 1).setNumberFormat('@');
  h.getRange(2, COL.secuencia, filas, 1).setNumberFormat('dd/mm/yyyy');

  crearHoja(HOJA_REGISTRO, ENCABEZADO_REGISTRO, '#d9ead3');
  crearHoja(HOJA_DIARIO, ENCABEZADO_DIARIO, '#cfe2f3');
  var config = crearHoja(HOJA_CONFIG, ['Ajuste', 'Valor'], '#fce5cd');
  if (config.getLastRow() < 2) {
    var ajustes = Object.keys(CONFIG_POR_DEFECTO).map(function (k) { return [k, CONFIG_POR_DEFECTO[k]]; });
    config.getRange(2, 1, ajustes.length, 2).setValues(ajustes);
    config.getRange(ajustes.length + 3, 1, 3, 1).setValues([
      ['La app usa estas pestañas: ' + HOJA_REGISTRO + ' (cada llamada o WhatsApp) y ' + HOJA_DIARIO + ' (resumen de cada día).'],
      ['La clave de Gemini NO va aquí: se guarda con el menú Mi Red App → Guardar clave de Gemini.'],
      ['Las columnas W a AJ de "' + HOJA_CONTACTOS + '" las mantiene la app.']
    ]);
  } else {
    // Hoja ya configurada antes: se agregan al final los ajustes nuevos que falten.
    var existentes = {};
    config.getRange(1, 1, config.getLastRow(), 1).getValues().forEach(function (r) { existentes[String(r[0])] = true; });
    var faltan = Object.keys(CONFIG_POR_DEFECTO).filter(function (k) { return !existentes[k]; })
      .map(function (k) { return [k, CONFIG_POR_DEFECTO[k]]; });
    if (faltan.length) config.getRange(config.getLastRow() + 1, 1, faltan.length, 2).setValues(faltan);
    _config = null;
  }
  agregarEstadoEquivocado();
  PropertiesService.getScriptProperties().deleteProperty('MENSAJES_SITUACION_V5');
  asegurarMensajesSituacion();
  olvidarCache();

  var props = PropertiesService.getScriptProperties();
  if (!props.getProperty('APP_TOKEN')) {
    props.setProperty('APP_TOKEN', Utilities.getUuid().replace(/-/g, ''));
  }
  hojaVentas();
  hojaCatalogo();
  // Las copias de seguridad necesitan permiso de Google Drive. Sin él, todo
  // lo demás se configura igual y solo quedan sin copias.
  try {
    carpetaCopias();
  } catch (e) {
    console.log('Sin permiso de Google Drive: no habrá copias de seguridad semanales. ' + e);
  }
  hojaVideos();
  actualizarTablero();
  instalarActivadores();
  // Aviso que no detiene el programa (un alert espera a que alguien toque
  // Aceptar en la hoja y, ejecutado desde el editor, agotaba el tiempo).
  console.log('Listo: la hoja quedó configurada para Mi Red Sheets.');
  libro().toast('La hoja quedó configurada. Siguiente paso: Implementar → nueva versión de la aplicación web.',
    'Mi Red: listo ✅', 15);
}

function crearHoja(nombre, encabezado, color) {
  var h = libro().getSheetByName(nombre);
  if (!h) {
    h = libro().insertSheet(nombre);
    h.getRange(1, 1, 1, encabezado.length).setValues([encabezado])
      .setFontWeight('bold').setBackground(color);
    h.setFrozenRows(1);
  }
  return h;
}

/** Agrega "Número equivocado" (nivel -1) a la lista de estados del embudo. */
function agregarEstadoEquivocado() {
  var embudo = libro().getSheetByName(HOJA_EMBUDO);
  if (!embudo) return;
  var estados = embudo.getRange('F4:F12').getValues().map(function (r) { return String(r[0]); });
  if (estados.indexOf(ESTADO_EQUIVOCADO) < 0 && estados[8] === '') {
    embudo.getRange('F12:G12').setValues([[ESTADO_EQUIVOCADO, -1]]);
  }
  var h = hojaContactos();
  var regla = SpreadsheetApp.newDataValidation()
    .requireValueInRange(embudo.getRange('$F$4:$F$12'), true).setAllowInvalid(false).build();
  h.getRange(2, COL.estado, h.getMaxRows() - 1, 1).setDataValidation(regla);
  var formula = h.getRange(2, COL.nivel).getFormula();
  if (formula && formula.indexOf('$F$4:$G$11') >= 0) {
    h.getRange(2, COL.nivel).setFormula(formula.replace('$F$4:$G$11', '$F$4:$G$12'));
  }
}

function instalarActivadores() {
  ScriptApp.getProjectTriggers().forEach(function (t) {
    var f = t.getHandlerFunction();
    if (['prepararDia', 'registrarHoy', 'copiaSeguridad', 'actualizarTablero', 'enviarResumenSemanal',
      'alEditar', 'alCambiar', 'calentarCache'].indexOf(f) >= 0) {
      ScriptApp.deleteTrigger(t);
    }
  });
  var hora = Number(leerConfig()['Hora del resumen diario (0-23)']);
  ScriptApp.newTrigger('prepararDia').timeBased().everyDays(1).atHour(4).create();
  ScriptApp.newTrigger('registrarHoy').timeBased().everyDays(1)
    .atHour(hora >= 0 && hora <= 23 ? hora : 21).create();
  ScriptApp.newTrigger('copiaSeguridad').timeBased().onWeekDay(ScriptApp.WeekDay.SUNDAY).atHour(3).create();
  ScriptApp.newTrigger('actualizarTablero').timeBased().everyDays(1).atHour(5).create();
  ScriptApp.newTrigger('enviarResumenSemanal').timeBased().onWeekDay(ScriptApp.WeekDay.SUNDAY).atHour(18).create();
  ScriptApp.newTrigger('alEditar').forSpreadsheet(libro()).onEdit().create();
  ScriptApp.newTrigger('alCambiar').forSpreadsheet(libro()).onChange().create();
  ScriptApp.newTrigger('calentarCache').timeBased().everyHours(1).create();
}

function guardarClaveGemini() {
  var ui = SpreadsheetApp.getUi();
  var r = ui.prompt('Clave de Gemini',
    'Pega tu clave de API de Gemini (Google AI Studio). Se guarda en las propiedades privadas ' +
    'del programa, no en la hoja.', ui.ButtonSet.OK_CANCEL);
  if (r.getSelectedButton() !== ui.Button.OK) return;
  var clave = r.getResponseText().trim();
  if (!clave) return;
  PropertiesService.getScriptProperties().setProperty('GEMINI_API_KEY', clave);
  ui.alert('Clave guardada. El registro diario usará Gemini.');
}

function verConexion() {
  var url = ScriptApp.getService().getUrl();
  var token = PropertiesService.getScriptProperties().getProperty('APP_TOKEN');
  var ui = SpreadsheetApp.getUi();
  if (!token) { ui.alert('Primero ejecuta "1. Configurar la hoja".'); return; }
  ui.alert('Datos para la app Mi Red Sheets',
    'Dirección de la aplicación web:\n' + (url || '(aún no publicada: Implementar → Nueva implementación → Aplicación web)') +
    '\n\nToken:\n' + token + '\n\nCópialos en la app (pantalla de configuración). ' +
    'No compartas el token: quien lo tenga puede leer y escribir tus contactos.',
    ui.ButtonSet.OK);
}

function prepararDiaDesdeMenu() {
  var n = prepararDia();
  SpreadsheetApp.getUi().alert('Bloque de hoy listo (' + n + ' cambios).');
}

function registrarHoyDesdeMenu() {
  var r = registrarHoy();
  SpreadsheetApp.getUi().alert('Registro de hoy', r.resumen, SpreadsheetApp.getUi().ButtonSet.OK);
}

// Para las pruebas en node (Apps Script ignora esta línea).
if (typeof module !== 'undefined') {
  module.exports = {
    sumarDias: sumarDias, asignarBloques: asignarBloques, aplicarAccion: aplicarAccion,
    estadisticasDelDia: estadisticasDelDia, resumenSinIA: resumenSinIA,
    primerNombre: primerNombre, buscarEn: buscarEn, formatearTelefono: formatearTelefono,
    promptResumen: promptResumen, esCandidato: esCandidato, conCambios: conCambios,
    porCalificar: porCalificar, enPausa: enPausa, sugerenciaPara: sugerenciaPara,
    horario: horario, horasQueContesta: horasQueContesta, contestaCerca: contestaCerca,
    embudo: embudo, conversion: conversion, porDia: porDia, resumenSemana: resumenSemana,
    agendar: agendar, validarCita: validarCita, promptCalificar: promptCalificar,
    leerSugerencia: leerSugerencia, sinTelefonos: sinTelefonos, mensajesPorSituacion: mensajesPorSituacion, marcarNoInteresado: marcarNoInteresado, valoresParaDeshacer: valoresParaDeshacer, esDelNegocio: esDelNegocio, calificar: calificar, aCache: aCache, deCache: deCache, partirEnTrozos: partirEnTrozos, bytesUtf8: bytesUtf8,
    promptNota: promptNota, leerNota: leerNota, diaSemana: diaSemana, fechaOriginal: fechaOriginal,
    cambiosPorInvitado: cambiosPorInvitado, contarInvitados: contarInvitados,
    problemasDeLimpieza: problemasDeLimpieza, unirContactos: unirContactos,
    normalizarCumple: normalizarCumple, proximosCumples: proximosCumples,
    normalizarEtiquetas: normalizarEtiquetas, contarEtiquetas: contarEtiquetas, coincidencias: coincidencias,
    siguientePasoSecuencia: siguientePasoSecuencia, iniciarSecuencia: iniciarSecuencia,
    avanzarSecuencia: avanzarSecuencia, calificacionAuto: calificacionAuto, filasImportadas: filasImportadas,
    diasEntre: diasEntre, interesadosOlvidados: interesadosOlvidados, estadoArranque: estadoArranque,
    numerosPeriodo: numerosPeriodo, temperatura: temperatura, nivelTemperatura: nivelTemperatura,
    segundaOportunidad: segundaOportunidad, promptPregunta: promptPregunta, aplicarPregunta: aplicarPregunta,
    porSemana: porSemana, correoResumenSemanal: correoResumenSemanal, htmlVideo: htmlVideo, finDeMes: finDeMes, temaDelDia: temaDelDia, promptEstado: promptEstado, promptPersona: promptPersona,
    resumenVentas: resumenVentas, mesAnterior: mesAnterior, valorNumero: valorNumero, primeraDesde: primeraDesde,
    explicarErrorGemini: explicarErrorGemini, configGemini: configGemini, elegirModeloGemini: elegirModeloGemini,
    buscarSocios: buscarSocios, pasoSeguimientoSocio: pasoSeguimientoSocio, resumenProduccion: resumenProduccion,
    resumenSocio: resumenSocio, promptSocios: promptSocios, equipoDe: equipoDe, haceCirculo: haceCirculo,
    tablaCompetencia: tablaCompetencia, diasRestantesMes: diasRestantesMes, planRango: planRango,
    recomprasPendientes: recomprasPendientes, rellenarMensaje: rellenarMensaje, promptObjecion: promptObjecion,
    leerObjecion: leerObjecion, objecionesParecidas: objecionesParecidas,
    horaValida: horaValida, accionesPendientes: accionesPendientes,
    clientesPorAvisar: clientesPorAvisar, rankingReferidos: rankingReferidos, sugerirTestimonios: sugerirTestimonios,
    productoDeInventario: productoDeInventario, embudoPorSegmento: embudoPorSegmento, ciudadesDe: ciudadesDe,
    contactosDeViaje: contactosDeViaje, sociosQuietos: sociosQuietos, promptReactivar: promptReactivar, quitarTelefonos: quitarTelefonos, leerPlanSocios: leerPlanSocios
  };
}
