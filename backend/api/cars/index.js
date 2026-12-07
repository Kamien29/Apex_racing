import { db } from '../../lib/db.js';
import { optionalPlayerId } from '../../lib/auth.js';
import { json, serverError } from '../../lib/http.js';

export async function GET(request) {
  try {
    const playerId = await optionalPlayerId(request);
    const rows = await db()`
      SELECT c.id,c.name,c.car_class AS "carClass",c.description,c.price_credits AS "priceCredits",
        c.required_xp AS "requiredXp",c.requires_car_id AS "requiresCarId",c.mass_kg AS "massKg",
        c.peak_torque_nm AS "peakTorqueNm",c.drivetrain,c.base_tire_mu AS "baseTireMu",c.sort_order AS "sortOrder",
        (pc.player_id IS NOT NULL) AS unlocked,
        COALESCE((p.xp>=c.required_xp AND p.credits>=c.price_credits
          AND (c.requires_car_id IS NULL OR EXISTS (SELECT 1 FROM player_cars prerequisite WHERE prerequisite.player_id=p.id AND prerequisite.car_id=c.requires_car_id))),FALSE) AS canUnlock
      FROM car_catalog c
      LEFT JOIN player_cars pc ON pc.car_id=c.id AND pc.player_id=${playerId}
      LEFT JOIN players p ON p.id=${playerId}
      WHERE c.is_available=TRUE
      ORDER BY c.sort_order ASC
    `;
    return json({ cars: rows, signedIn: Boolean(playerId) });
  } catch (error) { return serverError(error); }
}
