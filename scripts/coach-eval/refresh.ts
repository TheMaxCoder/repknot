// Offline proof only. A future source must supply independent, owner-scoped inventories
// bracketing the read. Computing counts from the returned pages cannot detect truncation.
import { healthSessions, type Row } from "../coach-sessions.ts";

interface Inventory {
  owner: string;
  sessions: { id: string; revision: number; exercises: { id: string; sets: number }[] }[];
}

export interface Batch {
  owner: string;
  rows: Row[];
  before: Inventory;
  after: Inventory;
}

export class InvalidSnapshot extends Error {}

function requireValid(ok: unknown): asserts ok {
  if (!ok) throw new InvalidSnapshot("Incomplete or inconsistent workout snapshot");
}

function id(value: unknown): string {
  requireValid(typeof value === "string" && value.trim().length > 0);
  return value;
}

function integer(value: number, min = 0): number {
  requireValid(Number.isSafeInteger(value) && value >= min);
  return value;
}

function unique<T extends Row>(rows: T[]) {
  requireValid(Array.isArray(rows));
  const index = new Map(rows.map((row) => [id(row.id), row]));
  requireValid(index.size === rows.length);
  return index;
}

function checkInventory(rows: Row[], owner: string, inventory: Inventory) {
  requireValid(inventory.owner === owner);
  const sessions = unique(inventory.sessions);
  requireValid(sessions.size === rows.length);
  for (const row of rows) {
    const expected = sessions.get(row.id);
    requireValid(expected && expected.revision === integer(row.revision, 1));
    const exercises = unique(expected.exercises);
    requireValid(Array.isArray(row.session_exercises) && exercises.size === row.session_exercises.length);
    for (const e of row.session_exercises) {
      requireValid(Array.isArray(e.session_sets) && exercises.get(e.id)?.sets === e.session_sets.length);
    }
  }
}

function child(row: Row, session: Row, ids: Set<string>, positions: Set<number>) {
  requireValid(row.user_id === session.user_id && row.session_id === session.id);
  requireValid(!ids.has(id(row.id)) && !positions.has(integer(row.position)));
  ids.add(row.id);
  positions.add(row.position);
}

function nullableNumber(value: number | null, min: number, whole = false) {
  requireValid(value === null || (Number.isFinite(value) && value >= min && (!whole || Number.isSafeInteger(value))));
  return value;
}

/** Either return both views from one complete read or reject the whole batch. No persistence. */
export function refreshViews({ owner, rows, before, after }: Batch) {
  id(owner);
  unique(rows);
  checkInventory(rows, owner, before);
  checkInventory(rows, owner, after);
  const exerciseIds = new Set<string>();
  const setIds = new Set<string>();
  const evidence = rows.map((s) => {
    requireValid(s.user_id === owner && typeof s.light === "boolean");
    requireValid(typeof s.performed_on === "string" && /^\d{4}-\d{2}-\d{2}$/.test(s.performed_on) &&
      Number.isFinite(Date.parse(s.performed_on)) && new Date(s.performed_on).toISOString().slice(0, 10) === s.performed_on);
    const positions = new Set<number>();
    return {
      id: s.id, number: integer(s.number, 1), revision: s.revision, performed_on: s.performed_on, light: s.light,
      exercises: s.session_exercises.map((e: Row) => {
        child(e, s, exerciseIds, positions);
        id(e.exercise_name);
        const setPositions = new Set<number>();
        return {
          exercise_id: id(e.exercise_id), position: e.position, planned_sets: nullableNumber(e.planned_sets, 1, true),
          sets: e.session_sets.map((t: Row) => {
            child(t, s, setIds, setPositions);
            requireValid(t.session_exercise_id === e.id && (t.unit === null || typeof t.unit === "string"));
            return {
              position: t.position, unit: t.unit, load: nullableNumber(t.load, 0),
              reps: nullableNumber(t.reps, 0.5), duration_s: nullableNumber(t.duration_s, 1, true),
              rir: nullableNumber(t.rir, 0, true),
            };
          }),
        };
      }),
    };
  });
  return { health: healthSessions(rows), evidence };
}
