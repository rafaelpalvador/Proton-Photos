package dev.rafaelpalvador.protonphotosclone.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [MediaMetadataEntity::class],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class ProtonPhotosDatabase : RoomDatabase() {

    abstract fun mediaMetadataDao(): MediaMetadataDao

    companion object {
        private const val DATABASE_NAME = "proton_photos.db"

        @Volatile
        private var instance: ProtonPhotosDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE media_metadata ADD COLUMN sha256 TEXT")
                db.execSQL("ALTER TABLE media_metadata ADD COLUMN cloud_link_id TEXT")
                db.execSQL("ALTER TABLE media_metadata ADD COLUMN cloud_volume_id TEXT")
                db.execSQL("ALTER TABLE media_metadata ADD COLUMN bucket_name TEXT")
            }
        }

        fun getInstance(context: Context): ProtonPhotosDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ProtonPhotosDatabase::class.java,
                    DATABASE_NAME
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
