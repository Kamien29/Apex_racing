import { db } from '../lib/db.js';
import { requirePlayer } from '../lib/auth.js';
import { json, readJson, serverError } from '../lib/http.js';

const PHYSICS_VERSION = 'apex-java-0.2.0';

export async function POST(request) {
  try {
    const auth = await requirePlayer(request);
    if (auth.error) return json({ error: auth.error }, auth.status);
    const body = await readJson(request);
    const trackId = String(body.trackId || '');
    const carId = String(body.carId || '');
    const lapTimeMs = Number(body.lapTimeMs);
    const driftScore = Math.max(0, Math.min(2_000_000_000, Math.floor(Number(body.driftScore || 0))));
    const physicsVersion = String(body.physicsVersion || '');
    if (!/^[a-z0-9-]{2,40}$/.test(trackId) || !/^[a-z0-9-]{2,40}$/.test(carId)) return json({ error: 'Invalid track or car.' }, 400);
    if (!Number.isInteger(lapTimeMs) || lapTimeMs < 15000 || lapTimeMs > 900000) return json({ error: 'Lap time outside accepted range.' }, 400);
    if (physicsVersion !== PHYSICS_VERSION) return json({ error: 'Physics version mismatch. Update the game client.' }, 409);
    const sql = db();
    const [track, ownership] = await Promise.all([
      sql`SELECT id,min_lap_ms FROM track_catalog WHERE id=${trackId} AND is_available=TRUE LIMIT 1`,
      sql`SELECT car_id FROM player_cars WHERE player_id=${auth.playerId} AND car_id=${carId} LIMIT 1`
    ]);
    if (!track[0]) return json({ error: 'Track not found.' }, 404);
    if (!ownership[0]) return json({ error: 'This driver has not unlocked that car.' }, 403);
    if (lapTimeMs < Number(track[0].min_lap_ms)) return json({ error: 'Lap time is below the basic plausibility threshold for this track.' }, 422);
    const recent = await sql`SELECT submitted_at FROM lap_records WHERE player_id=${auth.playerId} ORDER BY submitted_at DESC LIMIT 1`;
    if (recent[0] && (Date.now() - new Date(recent[0].submitted_at).getTime()) < 20000) {
      return json({ error: 'A new ranked result can be submitted after the cooldown.' }, 429);
    }

    const result = await sql`
      WITH inserted AS (
        INSERT INTO lap_records (player_id,track_id,car_id,lap_time_ms,drift_score,physics_version,is_valid,validation_note)
        VALUES (${auth.playerId},${trackId},${carId},${lapTimeMs},${driftScore},${PHYSICS_VERSION},TRUE,
          'accepted by range/version/ownership checks; no server-side replay validation')
        RETURNING id,player_id,track_id,car_id,lap_time_ms
      ), new_best AS (
        INSERT INTO personal_bests (player_id,track_id,car_id,lap_time_ms,lap_record_id,updated_at)
        SELECT player_id,track_id,car_id,lap_time_ms,id,NOW() FROM inserted
        ON CONFLICT (player_id,track_id,car_id) DO UPDATE
        SET lap_time_ms=EXCLUDED.lap_time_ms,lap_record_id=EXCLUDED.lap_record_id,updated_at=NOW()
        WHERE EXCLUDED.lap_time_ms < personal_bests.lap_time_ms
        RETURNING player_id
      ), rewarded AS (
        UPDATE players p
        SET xp=p.xp + 120,
            credits=p.credits + 650,
            races_completed=p.races_completed + 1,
            total_drift_score=p.total_drift_score + ${driftScore},
            updated_at=NOW()
        WHERE p.id=${auth.playerId}
        RETURNING p.xp,p.credits,p.races_completed
      )
      SELECT (SELECT id FROM inserted) AS "recordId",
        EXISTS (SELECT 1 FROM new_best) AS "personalBest",
        (SELECT xp FROM rewarded) AS xp,
        (SELECT credits FROM rewarded) AS credits,
        (SELECT races_completed FROM rewarded) AS "racesCompleted"
    `;
    return json({ accepted: true, ...result[0] }, 201);
  } catch (error) {
    if (error?.message?.includes('Request body') || error?.message?.includes('Invalid JSON')) return json({ error: error.message }, 400);
    return serverError(error);
  }
}
