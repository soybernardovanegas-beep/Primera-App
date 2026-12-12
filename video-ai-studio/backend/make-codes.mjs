// Genera códigos de acceso para tu equipo.  Uso:  node make-codes.mjs Ana Luis:20 Pedro:10
// Cada nombre puede llevar ":N" = máximo de subtítulos con IA por día (por defecto 30).
// Pega el JSON resultante en la variable ACCESS_CODES de Render, y manda a cada persona SOLO su propio código (por un canal privado).
// Los códigos aparecen una sola vez aquí: guárdalos. No los pegues en chats públicos ni en el repositorio.
import { randomBytes } from 'node:crypto';

const people = process.argv.slice(2);
if (!people.length) { console.error('Uso: node make-codes.mjs Ana Luis:20 Pedro:10'); process.exit(1); }
const cfg = {}; const rows = [];
for (const p of people) {
  const [name, n] = p.split(':');
  const code = randomBytes(18).toString('base64url');
  const limit = n ? Number(n) : 30;
  if (!name || !Number.isInteger(limit) || limit < 0) { console.error(`Entrada inválida: ${p}`); process.exit(1); }
  cfg[code] = { name, limits: { transcribe: limit, assistant: 100, generate: 100 } };
  rows.push(`${name.padEnd(16)} ${code}   (${limit} subtítulos/día)`);
}
console.log('\n== Código de cada persona (entrégalo en privado) ==');
console.log(rows.join('\n'));
console.log('\n== Valor para la variable ACCESS_CODES en Render (una sola línea) ==');
console.log(JSON.stringify(cfg));
console.log('\nTambién define ADMIN_CODE (otro código largo, solo tuyo) para ver el uso del equipo desde la app.');
