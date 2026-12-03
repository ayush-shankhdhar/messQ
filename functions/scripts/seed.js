// Usage (from /functions):  $env:GOOGLE_APPLICATION_CREDENTIALS="..\serviceAccountKey.json"; node scripts/seed.js
// Seeds demo data: menu items, queue info, mess settings, an announcement and today's + tomorrow's pickup slots.
// Safe to re-run: uses fixed document ids, so it overwrites rather than duplicates. Never commit serviceAccountKey.json.
const admin = require("firebase-admin");
admin.initializeApp();
const db = admin.firestore();
const now = Date.now();

const item = (id, name, description, category, mealType, price, vegetarian, ingredients = []) => ({
  itemId: id, name, description, category, mealType, price, imageUrl: "", available: true, vegetarian,
  ingredients, allergens: [], availableFrom: "", availableUntil: "", createdAt: now, updatedAt: now, createdBy: "seed",
});

const menu = [
  item("poha", "Poha", "Flattened rice with peanuts and curry leaves", "BREAKFAST", "BREAKFAST", 25, true, ["poha", "peanuts"]),
  item("idli-sambar", "Idli Sambar", "Steamed idlis with sambar and chutney", "BREAKFAST", "BREAKFAST", 30, true),
  item("aloo-paratha", "Aloo Paratha", "Stuffed paratha with curd", "BREAKFAST", "BREAKFAST", 35, true),
  item("veg-thali", "Veg Thali", "Roti, dal, sabzi, rice and salad", "LUNCH", "LUNCH", 70, true),
  item("rajma-chawal", "Rajma Chawal", "Kidney bean curry with steamed rice", "LUNCH", "LUNCH", 60, true),
  item("chicken-biryani", "Chicken Biryani", "Hyderabadi style with raita", "LUNCH", "LUNCH", 110, false),
  item("samosa", "Samosa", "Crispy potato samosa with chutney", "SNACKS", "SNACKS", 15, true),
  item("veg-sandwich", "Veg Sandwich", "Grilled sandwich with veggies", "SNACKS", "SNACKS", 40, true),
  item("paneer-butter-masala", "Paneer Butter Masala", "With two rotis", "DINNER", "DINNER", 90, true),
  item("egg-curry", "Egg Curry", "With rice or two rotis", "DINNER", "DINNER", 75, false),
  item("masala-chai", "Masala Chai", "Hot spiced tea", "BEVERAGES", "SNACKS", 10, true),
  item("cold-coffee", "Cold Coffee", "Chilled coffee with ice cream", "BEVERAGES", "SNACKS", 40, true),
  item("gulab-jamun", "Gulab Jamun", "Two pieces", "DESSERTS", "DINNER", 25, true),
];

const pad = (n) => String(n).padStart(2, "0");
const iso = (d) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
function slotsFor(date) {
  const out = [];
  for (let m = 9 * 60; m < 17 * 60; m += 30) { // 09:00 - 17:00, 30-minute slots
    const f = (x) => `${pad(Math.floor(x / 60))}:${pad(x % 60)}`;
    out.push({ slotId: `${iso(date)}_${f(m).replace(":", "")}`, date: iso(date), startTime: f(m), endTime: f(m + 30),
      capacity: 30, bookedCount: 0, available: true, createdAt: now, updatedAt: now });
  }
  return out;
}

(async () => {
  const batch = db.batch();
  menu.forEach((m) => batch.set(db.collection("menuItems").doc(m.itemId), m));
  const today = new Date(); const tomorrow = new Date(Date.now() + 86400000);
  [...slotsFor(today), ...slotsFor(tomorrow)].forEach((s) => batch.set(db.collection("pickupSlots").doc(s.slotId), s));
  batch.set(db.collection("queue").doc("main"), {
    currentQueueCount: 0, averageServiceTime: 2.0, lowThreshold: 5, highThreshold: 15, orderingPaused: false,
    statusOverride: "", servingNote: "", updatedAt: now, updatedBy: "seed",
  });
  batch.set(db.collection("settings").doc("mess"), { messName: "MessQ Mess", timings: "Breakfast 7-9, Lunch 12-2, Snacks 4-6, Dinner 7:30-9:30", updatedAt: now });
  batch.set(db.collection("announcements").doc("welcome"), {
    announcementId: "welcome", title: "Welcome to MessQ", description: "Order ahead, pick a slot and skip the queue.",
    createdAt: now, startAt: now, endAt: now + 30 * 86400000, active: true, createdBy: "seed",
  });
  await batch.commit();
  console.log(`Seeded ${menu.length} menu items, ${2 * 16} pickup slots, queue, settings and an announcement.`);
})().catch((e) => { console.error(e); process.exit(1); });
