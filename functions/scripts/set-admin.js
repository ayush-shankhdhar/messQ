// Usage (from /functions):  GOOGLE_APPLICATION_CREDENTIALS=../serviceAccountKey.json node scripts/set-admin.js admin@example.com
// Marks an EXISTING Firebase Auth user as admin (custom claim) and mirrors role in users/{uid}. Never commit serviceAccountKey.json.
const admin = require("firebase-admin");
admin.initializeApp();
(async () => {
  const email = process.argv[2];
  if (!email) { console.error("Provide the admin's email"); process.exit(1); }
  const user = await admin.auth().getUserByEmail(email);
  await admin.auth().setCustomUserClaims(user.uid, { admin: true });
  await admin.firestore().collection("users").doc(user.uid).set({
    uid: user.uid, email, fullName: user.displayName || "Mess Admin", role: "ADMIN", active: true,
    registrationNumber: "", department: "", hostel: "", phoneNumber: "", profileImageUrl: "", fcmToken: "",
    createdAt: Date.now(), updatedAt: Date.now(),
  }, { merge: true });
  console.log(`Done. ${email} (${user.uid}) is now ADMIN. The user must log out and in again.`);
})().catch((e) => { console.error(e); process.exit(1); });
