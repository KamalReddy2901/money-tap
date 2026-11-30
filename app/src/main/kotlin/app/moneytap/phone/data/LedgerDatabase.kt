package app.moneytap.phone.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Two physically separate database files:
 *  - money_tap_ledger.db  the owner's real ledger
 *  - money_tap_demo.db    synthetic demo data only
 * Demo records can never be written into the real ledger because they never share a file.
 *
 * Migrations: bump [version], add a Migration in [MIGRATIONS], commit the new JSON in app/schemas,
 * and add a test in LedgerMigrationTest. Destructive fallback is deliberately NOT enabled.
 */
@Database(
    entities = [TransactionEntity::class, CategoryEntity::class, MerchantRuleEntity::class, PresetEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class LedgerDatabase : RoomDatabase() {
    abstract fun transactions(): TransactionDao
    abstract fun categories(): CategoryDao
    abstract fun merchantRules(): MerchantRuleDao
    abstract fun presets(): PresetDao

    enum class Kind(val fileName: String) {
        REAL("money_tap_ledger.db"),
        DEMO("money_tap_demo.db"),
    }

    companion object {
        val MIGRATIONS = arrayOf<androidx.room.migration.Migration>()

        fun open(context: Context, kind: Kind): LedgerDatabase =
            Room.databaseBuilder(context.applicationContext, LedgerDatabase::class.java, kind.fileName)
                .addMigrations(*MIGRATIONS)
                .build()

        fun inMemory(context: Context): LedgerDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, LedgerDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }
}
