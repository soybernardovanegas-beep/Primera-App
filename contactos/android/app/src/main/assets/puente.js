// Reemplaza google.script.run dentro de la app Android.
(function () {
  var espera = {};
  var numero = 0;
  window.respuestaAndroid = function (id, texto) {
    var p = espera[id];
    delete espera[id];
    if (!p) return;
    var r;
    try { r = JSON.parse(texto); } catch (e) {
      r = { error: 'La hoja no respondió bien. Revisa la URL y que la implementación sea para "Cualquier persona".' };
    }
    if (r.error) p.mal(new Error(r.error)); else p.bien(r.ok);
  };
  function correr(bien, mal) {
    return new Proxy({}, {
      get: function (_, nombre) {
        if (nombre === 'withSuccessHandler') return function (f) { return correr(f, mal); };
        if (nombre === 'withFailureHandler') return function (f) { return correr(bien, f); };
        return function (dato) {
          var id = ++numero;
          espera[id] = { bien: bien, mal: mal };
          Android.llamar(id, nombre, JSON.stringify({ dato: dato === undefined ? null : dato }));
        };
      }
    });
  }
  window.google = { script: { get run() { return correr(); } } };
  document.addEventListener('DOMContentLoaded', function () {
    var b = document.createElement('button');
    b.textContent = '⚙';
    b.title = 'Conexión';
    b.style.cssText = 'position:absolute;right:10px;top:10px;background:none;border:0;color:#fff;font-size:22px;padding:6px';
    b.onclick = function () { Android.configurar(); };
    document.body.appendChild(b);
  });
})();
