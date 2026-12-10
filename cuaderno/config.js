// Configuración opcional de la nube (Supabase). La clave "anon/public" es pública por diseño:
// la seguridad real la dan las políticas RLS de supabase/schema.sql.
// Si la dejas vacía, cada usuario puede pegar URL y clave en Ajustes → Nube.
window.CUADERNO_CONFIG = { supabaseUrl: '', supabaseKey: '' };
