import { neon } from '@neondatabase/serverless';

let cachedSql;
export function db() {
  const connectionString = process.env.DATABASE_URL;
  if (!connectionString) throw new Error('DATABASE_URL is not configured in Vercel.');
  if (!cachedSql) cachedSql = neon(connectionString);
  return cachedSql;
}
