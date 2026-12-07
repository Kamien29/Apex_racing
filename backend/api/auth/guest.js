import { db } from '../../lib/db.js';
import { createSession } from '../../lib/auth.js';
import { json, readJson, serverError, isValidUsername } from '../../lib/http.js';

export async function POST(request) {
  try {
    const body = await readJson(request);
    const username = String(body.username || '').trim();
    if (!isValidUsername(username)) return json({ error: 'Driver tag must be 3–18 letters, digits or underscores.' }, 400);
    const sql = db();
    const rows = await sql`
      WITH new_player AS (
        INSERT INTO players (username, is_guest)
        VALUES (${username}, TRUE)
        RETURNING id, username, xp, credits
      ), starter AS (
        INSERT INTO player_cars (player_id, car_id)
        SELECT id, 'club-rwd' FROM new_player
        ON CONFLICT DO NOTHING
        RETURNING player_id
      )
      SELECT id, username, xp, credits FROM new_player
    `;
    if (!rows[0]) return json({ error: 'Could not create driver.' }, 500);
    const token = await createSession(sql, rows[0].id);
    return json({ token, player: rows[0], accountType: 'guest' }, 201);
  } catch (error) {
    if (error?.code === '23505') return json({ error: 'That driver tag is already taken.' }, 409);
    if (error?.message?.includes('Request body') || error?.message?.includes('Invalid JSON')) return json({ error: error.message }, 400);
    return serverError(error);
  }
}
