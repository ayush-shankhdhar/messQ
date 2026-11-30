const { initializeTestEnvironment, assertSucceeds, assertFails } = require("@firebase/rules-unit-testing");
const fs = require("fs");
const test = require("node:test");
let env;
test.before(async () => { env = await initializeTestEnvironment({ projectId: "demo-messq", firestore: { rules: fs.readFileSync("../firestore.rules", "utf8"), host: "127.0.0.1", port: 8080 } }); });
test.after(async () => env.cleanup());
const student = (uid = "s1") => env.authenticatedContext(uid).firestore();
const admin = () => env.authenticatedContext("a1", { admin: true }).firestore();
const profile = (uid, role = "STUDENT") => ({ uid, role, email: "a@b.c", registrationNumber: "REG123" });

test("student can create own STUDENT profile but not ADMIN", async () => {
  await assertSucceeds(student().doc("users/s1").set(profile("s1")));
  await assertFails(student("s2").doc("users/s2").set(profile("s2", "ADMIN")));
});
test("student cannot change role or read others", async () => {
  await env.withSecurityRulesDisabled((c) => c.firestore().doc("users/s3").set(profile("s3")));
  await assertFails(student("s3").doc("users/s3").update({ role: "ADMIN" }));
  await assertFails(student("s1").doc("users/s3").get());
});
test("menu: students read, only admins write", async () => {
  await assertFails(student().doc("menuItems/x").set({ name: "x" }));
  await assertSucceeds(admin().doc("menuItems/x").set({ name: "x" }));
  await assertSucceeds(student().doc("menuItems/x").get());
});
test("orders cannot be written by clients; owners can read", async () => {
  await env.withSecurityRulesDisabled((c) => c.firestore().doc("orders/o1").set({ userId: "s1" }));
  await assertFails(student().doc("orders/o2").set({ userId: "s1" }));
  await assertFails(admin().doc("orders/o1").update({ orderStatus: "COMPLETED" }));
  await assertSucceeds(student().doc("orders/o1").get());
  await assertFails(student("s9").doc("orders/o1").get());
});
test("slot bookedCount cannot be modified by admin client", async () => {
  await env.withSecurityRulesDisabled((c) => c.firestore().doc("pickupSlots/p1").set({ bookedCount: 2, capacity: 5, available: true }));
  await assertFails(admin().doc("pickupSlots/p1").update({ bookedCount: 0 }));
  await assertSucceeds(admin().doc("pickupSlots/p1").update({ capacity: 6 }));
  await assertFails(admin().doc("pickupSlots/p1").update({ capacity: 1 }));
});
test("feedback ownership + rating bounds", async () => {
  await assertSucceeds(student().doc("feedback/f1").set({ userId: "s1", rating: 5, comment: "ok" }));
  await assertFails(student().doc("feedback/f2").set({ userId: "other", rating: 5, comment: "" }));
  await assertFails(student().doc("feedback/f3").set({ userId: "s1", rating: 9, comment: "" }));
});
test("unauthenticated cannot read anything", async () => {
  await assertFails(env.unauthenticatedContext().firestore().doc("menuItems/x").get());
});
