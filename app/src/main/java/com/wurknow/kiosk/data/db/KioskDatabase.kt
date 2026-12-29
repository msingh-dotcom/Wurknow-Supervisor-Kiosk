package com.wurknow.kiosk.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [PunchEntity::class, EmployeeEntity::class, OptionEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class KioskDatabase : RoomDatabase() {
    abstract fun punches(): PunchDao
    abstract fun employees(): EmployeeDao
    abstract fun options(): OptionDao

    companion object {
        /** The database file is encrypted with SQLCipher; the key lives in Android Keystore-backed prefs. */
        fun create(context: Context, passphrase: ByteArray): KioskDatabase {
            System.loadLibrary("sqlcipher")
            return Room.databaseBuilder(context, KioskDatabase::class.java, "kiosk.db")
                .openHelperFactory(SupportOpenHelperFactory(passphrase))
                .build()
        }
    }
}
