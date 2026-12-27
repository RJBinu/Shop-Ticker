package com.example

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.SettingsRepository
import com.example.domain.ShoppingCategory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AisleOrderAndMigrationTest {

    @Test
    fun `settings repository saves resets and prunes categoryOrder on custom delete`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)
        val added = repo.addCustomCategory("Pet Care", 2)!!
        val order = listOf(ShoppingCategory.FROZEN.code, added.code, ShoppingCategory.PRODUCE.code)

        repo.setCategoryOrder(order)
        assertEquals(order, repo.settings.first().categoryOrder)

        repo.deleteCustomCategory(added.code)
        assertEquals(
            listOf(ShoppingCategory.FROZEN.code, ShoppingCategory.PRODUCE.code),
            repo.settings.first().categoryOrder
        )

        repo.resetCategoryOrder()
        assertTrue(repo.settings.first().categoryOrder.isEmpty())
    }

    @Test
    fun `migration 9 to 10 drops saved_recipes while preserving shopping tables`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(9) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS shopping_lists (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL)"
                    )
                    db.execSQL(
                        "INSERT INTO shopping_lists (title) VALUES ('Weekend Shop')"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS saved_recipes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL)"
                    )
                    db.execSQL(
                        "INSERT INTO saved_recipes (title) VALUES ('Pasta')"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val db = helper.writableDatabase
        AppDatabase.MIGRATION_9_10.migrate(db)

        db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='saved_recipes'").use { cursor ->
            assertFalse(cursor.moveToFirst())
        }
        db.query("SELECT title FROM shopping_lists").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Weekend Shop", cursor.getString(0))
        }
        helper.close()
    }
}
