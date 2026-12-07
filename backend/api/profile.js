import { db } from '../lib/db.js';
import { requirePlayer } from '../lib/auth.js';
import { json, readJson, serverError, isValidUsername } from '../lib/http.js';

export async function GET(request) {
  try {
    const auth = await requirePlayer(request);
    if (auth.error) return json({ error: auth.error }, auth.status);
    const rows = await db()`
      SELECT p.id,p.email,p.username,p.is_guest,p.xp,p.credits,p.races_completed,p.total_drift_score,p.avatar_color,p.created_at,
        (SELECT COUNT(*)::int FROM player_cars pc WHERE pc.player_id=p.id) AS unlocked_cars,
        (SELECT COUNT(*)::int FROM lap_records lr WHERE lr.player_id=p.id AND lr.is_valid=TRUE) AS submitted_laps,
        (SELECT MIN(pb.lap_time_ms) FROM personal_bests pb WHERE pb.player_id=p.id) AS best_any_lap_ms
      FROM players p WHERE p.id=${auth.playerId} LIMIT 1
    `;
    if (!rows[0]) return json({ error: 'Driver profile not found.' }, 404);
    return json({ player: rows[0] });
  } catch (error) { return serverError(error); }
}

export async function PATCH(request) {
  try {
    const auth = await requirePlayer(request);
    if (auth.error) return json({ error: auth.error }, auth.status);
    const body = await readJson(request);
    const username = String(body.username || '').trim();
    if (!isValidUsername(username)) return json({ error: 'Driver tag must be 3–18 letters, digits or underscores.' }, 400);
    const rows = await db()`
      UPDATE players SET username=${username}, updated_at=NOW()
      WHERE id=${auth.playerId} RETURNING id,username,xp,credits,races_completed
    `;
    if (!rows[0]) return json({ error: 'Driver profile not found.' }, 404);
    return json({ player: rows[0] });
  } catch (error) {
    if (error?.code === '23505') return json({ error: 'That driver tag is already taken.' }, 409);
    if (error?.message?.includes('Request body') || error?.message?.includes('Invalid JSON')) return json({ error: error.message }, 400);
    return serverError(error);
  }
}
