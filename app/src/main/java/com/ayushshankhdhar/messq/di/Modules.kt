package com.ayushshankhdhar.messq.di

import android.content.Context
import androidx.room.Room
import com.ayushshankhdhar.messq.core.constants.Constants
import com.ayushshankhdhar.messq.data.local.database.AppDatabase
import com.ayushshankhdhar.messq.data.local.database.CacheDao
import com.ayushshankhdhar.messq.data.repository.*
import com.ayushshankhdhar.messq.domain.repository.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.storage.FirebaseStorage
import com.google.gson.Gson
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class ApplicationScope

@Module @InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton fun auth(): FirebaseAuth = FirebaseAuth.getInstance()
    @Provides @Singleton fun firestore(): FirebaseFirestore = FirebaseFirestore.getInstance()
    @Provides @Singleton fun functions(): FirebaseFunctions = FirebaseFunctions.getInstance(Constants.FUNCTIONS_REGION)
    @Provides @Singleton fun storage(): FirebaseStorage = FirebaseStorage.getInstance()
    @Provides @Singleton fun messaging(): FirebaseMessaging = FirebaseMessaging.getInstance()
    @Provides @Singleton fun gson(): Gson = Gson()
    @Provides @Singleton fun database(@ApplicationContext c: Context): AppDatabase =
        Room.databaseBuilder(c, AppDatabase::class.java, "messq.db").fallbackToDestructiveMigration().build()
    @Provides fun cacheDao(db: AppDatabase): CacheDao = db.cacheDao()
    @Provides @Singleton @ApplicationScope fun scope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}

@Module @InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton abstract fun auth(i: AuthRepositoryImpl): AuthRepository
    @Binds @Singleton abstract fun user(i: UserRepositoryImpl): UserRepository
    @Binds @Singleton abstract fun storage(i: StorageRepositoryImpl): StorageRepository
    @Binds @Singleton abstract fun menu(i: MenuRepositoryImpl): MenuRepository
    @Binds @Singleton abstract fun order(i: OrderRepositoryImpl): OrderRepository
    @Binds @Singleton abstract fun queue(i: QueueRepositoryImpl): QueueRepository
    @Binds @Singleton abstract fun booking(i: BookingRepositoryImpl): BookingRepository
    @Binds @Singleton abstract fun feedback(i: FeedbackRepositoryImpl): FeedbackRepository
    @Binds @Singleton abstract fun notification(i: NotificationRepositoryImpl): NotificationRepository
    @Binds @Singleton abstract fun announcement(i: AnnouncementRepositoryImpl): AnnouncementRepository
    @Binds @Singleton abstract fun chat(i: ChatRepositoryImpl): ChatRepository
    @Binds @Singleton abstract fun cart(i: CartRepositoryImpl): CartRepository
}
