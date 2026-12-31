package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ShoppingListEntity::class,
        ShoppingItemEntity::class,
        AuditRecordEntity::class,
        NoteEntity::class,
        StapleTemplateEntity::class,
        StapleTemplateItemEntity::class
    ],
    version = 11,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun shoppingDao(): ShoppingDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE shopping_items ADD COLUMN category TEXT NOT NULL DEFAULT 'OTHER'"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shopping_items ADD COLUMN checkedAt INTEGER")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS shopped_audit_log (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        sourceItemId INTEGER,
                        listId INTEGER NOT NULL,
                        listTitle TEXT NOT NULL,
                        itemName TEXT NOT NULL,
                        quantity REAL NOT NULL,
                        unit TEXT NOT NULL,
                        category TEXT NOT NULL,
                        shoppedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_shopped_audit_log_shoppedAt ON shopped_audit_log (shoppedAt)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_shopped_audit_log_sourceItemId ON shopped_audit_log (sourceItemId)"
                )
                db.execSQL(
                    """
                    UPDATE shopping_items
                    SET checkedAt = createdAt
                    WHERE isChecked = 1 AND checkedAt IS NULL
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO shopped_audit_log (
                        sourceItemId, listId, listTitle, itemName, quantity, unit, category, shoppedAt
                    )
                    SELECT
                        si.id,
                        si.listId,
                        COALESCE(sl.title, 'Shopping List'),
                        si.name,
                        si.quantity,
                        si.unit,
                        si.category,
                        COALESCE(si.checkedAt, sl.updatedAt, si.createdAt)
                    FROM shopping_items si
                    LEFT JOIN shopping_lists sl ON sl.id = si.listId
                    WHERE si.isChecked = 1
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS notes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        header TEXT NOT NULL,
                        body TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_notes_createdAt ON notes (createdAt)"
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shopping_lists ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE shopping_items ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS staple_templates (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_staple_templates_updatedAt ON staple_templates (updatedAt)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS staple_template_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        templateId INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        note TEXT NOT NULL DEFAULT '',
                        quantity REAL NOT NULL,
                        unit TEXT NOT NULL,
                        category TEXT NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        FOREIGN KEY(templateId) REFERENCES staple_templates(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_staple_template_items_templateId ON staple_template_items (templateId)"
                )
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shopping_lists ADD COLUMN deletedAt INTEGER DEFAULT NULL")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN deletedAt INTEGER DEFAULT NULL")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS saved_recipes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        summary TEXT NOT NULL DEFAULT '',
                        sourceUrl TEXT NOT NULL DEFAULT '',
                        sourcePlatform TEXT NOT NULL DEFAULT 'WEB',
                        sourceCaption TEXT NOT NULL DEFAULT '',
                        servings INTEGER NOT NULL DEFAULT 2,
                        desiredServings INTEGER NOT NULL DEFAULT 2,
                        prepTimeMinutes INTEGER NOT NULL DEFAULT 0,
                        cookTimeMinutes INTEGER NOT NULL DEFAULT 0,
                        mealPlanDay TEXT NOT NULL DEFAULT '',
                        ingredientsJson TEXT NOT NULL,
                        stepsJson TEXT NOT NULL,
                        completedStepNumbersCsv TEXT NOT NULL DEFAULT '',
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_saved_recipes_updatedAt ON saved_recipes (updatedAt)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_saved_recipes_createdAt ON saved_recipes (createdAt)"
                )
            }
        }

        internal val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS saved_recipes")
            }
        }

        internal val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shopping_lists ADD COLUMN budget REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE shopping_items ADD COLUMN unitPrice REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE shopped_audit_log ADD COLUMN unitPrice REAL DEFAULT NULL")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "daycart_database"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
