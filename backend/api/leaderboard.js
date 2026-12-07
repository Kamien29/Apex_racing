import { db } from '../lib/db.js';
import { json, serverError } from '../lib/http.js';

export async function GET(request) {
  try {
    const url = new URL(request.url);
    const trackId = url.searchParams.get('trackId') || 'harbor-gp';
    const limit = Math.max(1, Math.min(50, Number(url.searchParams.get('limit') || 20)));
    const track = await db()`SELECT id,name FROM track_catalog WHERE id=${trackId} AND is_available=TRUE LIMIT 1`;
    if (!track[0]) return json({ error: 'Track not found.' }, 404);
    const rows = await db()`
      SELECT ROW_NUMBER() OVER (ORDER BY best.lap_time_ms ASC, best.updated_at ASC)::int AS rank,
        p.username,c.name AS "carName",c.car_class AS "carClass",best.lap_time_ms AS "lapTimeMs",best.updated_at AS "updatedAt"
      FROM (
        SELECT DISTINCT ON (pb.player_id) pb.player_id,pb.car_id,pb.lap_time_ms,pb.updated_at
        FROM personal_bests pb
        JOIN lap_records lr ON lr.id=pb.lap_record_id AND lr.is_valid=TRUE
        WHERE pb.track_id=${trackId}
        ORDER BY pb.player_id,pb.lap_time_ms ASC,pb.updated_at ASC
      ) best
      JOIN players p ON p.id=best.player_id
      JOIN car_catalog c ON c.id=best.car_id
      ORDER BY best.lap_time_ms ASC,best.updated_at ASC
      LIMIT ${limit}
    `;
    return json({ track: track[0], rows });
  } catch (error) { return serverError(error); }
}
