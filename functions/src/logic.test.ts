import test from "node:test";
import assert from "node:assert/strict";
import { canTransition, isSlotPast, time12 } from "./logic";

test("valid and invalid transitions", () => {
  assert.equal(canTransition("PENDING", "CONFIRMED"), true);
  assert.equal(canTransition("PENDING", "COMPLETED"), false);
  assert.equal(canTransition("PREPARING", "COMPLETED"), false);
  assert.equal(canTransition("COMPLETED", "CANCELLED"), false);
});
test("slot past detection", () => {
  const at = new Date("2026-11-30T08:30:00Z"); // 14:00 in Asia/Kolkata
  assert.equal(isSlotPast({ date: "2026-11-30", endTime: "13:45" }, "Asia/Kolkata", at), true);
  assert.equal(isSlotPast({ date: "2026-11-30", endTime: "14:15" }, "Asia/Kolkata", at), false);
  assert.equal(isSlotPast({ date: "2026-12-01", endTime: "09:00" }, "Asia/Kolkata", at), false);
});
test("time12", () => { assert.equal(time12("13:05"), "01:05 PM"); assert.equal(time12("00:00"), "12:00 AM"); });
