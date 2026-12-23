package dev.pulkit.traillog.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.pulkit.traillog.core.FakeTrailApi
import dev.pulkit.traillog.core.ReportRepository
import dev.pulkit.traillog.core.ReportStore
import dev.pulkit.traillog.core.SyncEngine
import dev.pulkit.traillog.core.SyncScheduler
import dev.pulkit.traillog.core.TrailApi
import dev.pulkit.traillog.data.RoomReportStore
import dev.pulkit.traillog.data.TrailLogDatabase
import dev.pulkit.traillog.sync.WorkManagerSyncScheduler
import java.util.UUID
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): TrailLogDatabase =
        Room.databaseBuilder(context, TrailLogDatabase::class.java, "traillog.db").build()

    @Provides
    @Singleton
    fun store(database: TrailLogDatabase): ReportStore = RoomReportStore(database.reportDao())

    @Provides
    @Singleton
    fun fakeApi(): FakeTrailApi = FakeTrailApi(now = System::currentTimeMillis)

    /** To use a real backend, return a Retrofit implementation here. Nothing else changes. */
    @Provides
    fun api(fake: FakeTrailApi): TrailApi = fake

    @Provides
    @Singleton
    fun syncEngine(store: ReportStore, api: TrailApi): SyncEngine = SyncEngine(store, api)

    @Provides
    fun scheduler(impl: WorkManagerSyncScheduler): SyncScheduler = impl

    @Provides
    @Singleton
    fun repository(
        store: ReportStore,
        syncEngine: SyncEngine,
        scheduler: SyncScheduler,
    ): ReportRepository = ReportRepository(
        store = store,
        syncEngine = syncEngine,
        scheduler = scheduler,
        now = System::currentTimeMillis,
        newId = { UUID.randomUUID().toString() },
    )
}
