import { db } from '../lib/db.js';
import { json, serverError } from '../lib/http.js';

export async function GET() {
  try {
    const rows = await db()`SELECT NOW() AS server_time, current_database() AS database_name`;
    return json({ ok: true, service: 'apex-racing-api', database: 'connected', serverTime: rows[0].server_time });
  } catch (error) { return serverError(error); }
}
