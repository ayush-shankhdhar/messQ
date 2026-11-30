export type Status = "PENDING" | "CONFIRMED" | "PREPARING" | "READY_FOR_PICKUP" | "COMPLETED" | "CANCELLED";

const TRANSITIONS: Record<Status, Status[]> = {
  PENDING: ["CONFIRMED", "CANCELLED"],
  CONFIRMED: ["PREPARING", "CANCELLED"],
  PREPARING: ["READY_FOR_PICKUP", "CANCELLED"],
  READY_FOR_PICKUP: ["COMPLETED", "CANCELLED"],
  COMPLETED: [],
  CANCELLED: [],
};

export const isStatus = (s: unknown): s is Status => typeof s === "string" && s in TRANSITIONS;
export const canTransition = (from: Status, to: Status): boolean => TRANSITIONS[from].includes(to);

/** Current date/time in the mess time zone as {date:"yyyy-MM-dd", time:"HH:mm"}. */
export function nowInZone(tz: string, at: Date = new Date()): { date: string; time: string } {
  const s = at.toLocaleString("sv-SE", { timeZone: tz, hour12: false }); // "2026-11-30 14:05:09"
  return { date: s.slice(0, 10), time: s.slice(11, 16) };
}

export function isSlotPast(slot: { date: string; endTime: string }, tz: string, at: Date = new Date()): boolean {
  const n = nowInZone(tz, at);
  return slot.date < n.date || (slot.date === n.date && slot.endTime <= n.time);
}

export function time12(hhmm: string): string {
  const [h, m] = hhmm.split(":").map(Number);
  return `${String(h % 12 === 0 ? 12 : h % 12).padStart(2, "0")}:${String(m).padStart(2, "0")} ${h >= 12 ? "PM" : "AM"}`;
}
