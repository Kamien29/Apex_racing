import { db } from '../../lib/db.js';
import { createSession, hashPassword } from '../../lib/auth.js';
import { json, readJson, serverError, isValidEmail, isValidUsername } from '../../lib/http.js';

export async function POST(request) {
  try {
    const body = await readJson(request);
    const email = String(body.email || '').trim().toLowerCase();
    const username = String(body.username || '').trim();
    const password = String(body.password || '');
    if (!isValidEmail(email)) return json({ error: 'Valid e-mail address required.' }, 400);
    if (!isValidUsername(username)) return json({ error: 'Driver tag must be 3–18 letters, digits or underscores.' }, 400);
    if (password.length < 10 || password.length > 128) return json({ error: 'Password must be 10–128 characters.' }, 400);
    const sql = db();
    const rows = await sql`
      WITH new_player AS (
        INSERT INTO players (email, username, password_hash, is_guest)
        VALUES (${email}, ${username}, ${hashPassword(password)}, FALSE)
        RETURNING id, email, username, xp, credits
      ), starter AS (
        INSERT INTO player_cars (player_id, car_id)
        SELECT id, 'club-rwd' FROM new_player ON CONFLICT DO NOTHING
      )
      SELECT id, email, username, xp, credits FROM new_player
    `;
    if (!rows[0]) return json({ error: 'Could not create account.' }, 500);
    const token = await createSession(sql, rows[0].id);
    return json({ token, player: rows[0], accountType: 'registered' }, 201);
  } catch (error) {
    if (error?.code === '23505') return json({ error: 'E-mail or driver tag is already in use.' }, 409);
    if (error?.message?.includes('Request body') || error?.message?.includes('Invalid JSON')) return json({ error: error.message }, 400);
    return serverError(error);
  }
}
