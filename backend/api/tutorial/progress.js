import { db } from '../../lib/db.js';
import { requirePlayer } from '../../lib/auth.js';
import { json, readJson, serverError } from '../../lib/http.js';

export async function GET(request) {
  try {
    const auth = await requirePlayer(request);
    if (auth.error) return json({ error: auth.error }, auth.status);
    const rows = await db()`
      SELECT lesson_id AS "lessonId",stars,completed_at AS "completedAt"
      FROM tutorial_progress WHERE player_id=${auth.playerId} ORDER BY lesson_id ASC
    `;
    return json({ progress: rows });
  } catch (error) { return serverError(error); }
}

export async function POST(request) {
  try {
    const auth = await requirePlayer(request);
    if (auth.error) return json({ error: auth.error }, auth.status);
    const body = await readJson(request);
    const lessonId = String(body.lessonId || '');
    const stars = Number(body.stars || 0);
    if (!/^lesson-[1-6]$/.test(lessonId)) return json({ error: 'Unknown tutorial lesson.' }, 400);
    if (!Number.isInteger(stars) || stars < 0 || stars > 3) return json({ error: 'Stars must be between 0 and 3.' }, 400);
    const rows = await db()`
      INSERT INTO tutorial_progress (player_id,lesson_id,stars,completed_at,updated_at)
      VALUES (${auth.playerId},${lessonId},${stars},CASE WHEN ${stars}>0 THEN NOW() ELSE NULL END,NOW())
      ON CONFLICT (player_id,lesson_id) DO UPDATE
      SET stars=GREATEST(tutorial_progress.stars,EXCLUDED.stars),
          completed_at=COALESCE(tutorial_progress.completed_at,EXCLUDED.completed_at),updated_at=NOW()
      RETURNING lesson_id AS "lessonId",stars,completed_at AS "completedAt"
    `;
    return json({ progress: rows[0] });
  } catch (error) {
    if (error?.message?.includes('Request body') || error?.message?.includes('Invalid JSON')) return json({ error: error.message }, 400);
    return serverError(error);
  }
}
