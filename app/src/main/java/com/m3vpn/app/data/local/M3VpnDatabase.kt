package com.m3vpn.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.m3vpn.app.data.local.dao.MeasurementDao
import com.m3vpn.app.data.local.dao.ServerDao
import com.m3vpn.app.data.local.dao.ServerSubscriptionDao
import com.m3vpn.app.data.local.dao.SubscriptionDao
import com.m3vpn.app.data.local.entity.MeasurementEntity
import com.m3vpn.app.data.local.entity.ServerEntity
import com.m3vpn.app.data.local.entity.ServerSubscriptionCrossRef
import com.m3vpn.app.data.local.entity.SubscriptionEntity

@Database(
    entities = [
        ServerEntity::class,
        SubscriptionEntity::class,
        ServerSubscriptionCrossRef::class,
        MeasurementEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class M3VpnDatabase : RoomDatabase() {
    abstract fun serverDao(): ServerDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun serverSubscriptionDao(): ServerSubscriptionDao
    abstract fun measurementDao(): MeasurementDao

    companion object {
        const val DATABASE_NAME = "m3vpn.db"

        fun create(context: Context): M3VpnDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                M3VpnDatabase::class.java,
                DATABASE_NAME
            ).build()
    }
}
