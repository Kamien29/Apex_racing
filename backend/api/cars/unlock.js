import { db } from '../../lib/db.js';
import { requirePlayer } from '../../lib/auth.js';
import { json, readJson, serverError } from '../../lib/http.js';

export async function POST(request) {
  try {
    const auth = await requirePlayer(request);
    if (auth.error) return json({ error: auth.error }, auth.status);
    const body = await readJson(request);
    const carId = String(body.carId || '');
    if (!/^[a-z0-9-]{2,40}$/.test(carId)) return json({ error: 'Invalid car id.' }, 400);
    const sql = db();
    const rows = await sql`
      WITH chosen AS (
        SELECT id,price_credits,required_xp,requires_car_id FROM car_catalog
        WHERE id=${carId} AND is_available=TRUE
      ), debited AS (
        UPDATE players p
        SET credits=p.credits-chosen.price_credits, updated_at=NOW()
        FROM chosen
        WHERE p.id=${auth.playerId}
          AND p.credits>=chosen.price_credits
          AND p.xp>=chosen.required_xp
          AND NOT EXISTS (SELECT 1 FROM player_cars current WHERE current.player_id=p.id AND current.car_id=chosen.id)
          AND (chosen.requires_car_id IS NULL OR EXISTS (
            SELECT 1 FROM player_cars previous WHERE previous.player_id=p.id AND previous.car_id=chosen.requires_car_id
          ))
        RETURNING p.id
      ), unlocked AS (
        INSERT INTO player_cars (player_id,car_id)
        SELECT id,${carId} FROM debited
        ON CONFLICT DO NOTHING
        RETURNING player_id,car_id
      )
      SELECT u.car_id,p.xp,p.credits
      FROM unlocked u JOIN players p ON p.id=u.player_id
    `;
    if (!rows[0]) return json({ error: 'Car is unavailable, already unlocked, or you do not meet the XP / credits / prerequisite requirement.' }, 409);
    return json({ unlocked: true, carId: rows[0].car_id, xp: rows[0].xp, credits: rows[0].credits });
  } catch (error) {
    if (error?.message?.includes('Request body') || error?.message?.includes('Invalid JSON')) return json({ error: error.message }, 400);
    return serverError(error);
  }
}
