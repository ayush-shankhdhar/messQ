package com.ayushshankhdhar.messq.core.constants

object Constants {
    const val MESS_ID = "main"
    const val FUNCTIONS_REGION = "us-central1"
    const val ANNOUNCEMENT_TOPIC = "announcements"
    const val CHANNEL_ID = "messq_updates"
    const val MAX_CHAT_LENGTH = 500
    /** Campus blocks and the canteens inside each block. Keep in sync with BLOCK_COUNT / CANTEENS in functions/src/index.ts. */
    const val BLOCK_COUNT = 60
    val BLOCKS = (1..BLOCK_COUNT).map { "Block $it" }
    val CANTEENS = listOf("6th Floor Canteen", "Ground Floor Canteen", "3rd Floor Canteen")
    /** Pickup slots are only offered between these times (24h HH:mm). */
    const val PICKUP_OPEN = "09:00"
    const val PICKUP_CLOSE = "17:00"
    val FEEDBACK_CATEGORIES = listOf("Food quality", "Food quantity", "Service", "Cleanliness", "Overall experience")
}
