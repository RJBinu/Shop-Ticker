package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.ReceiptScannerService
import com.example.data.AppDatabase
import com.example.data.AuditRecordEntity
import com.example.data.LocalBackupManager
import com.example.data.SettingsRepository
import com.example.data.ShoppingItemEntity
import com.example.data.ShoppingListEntity
import com.example.data.ShoppingRepository
import com.example.data.WORKSPACE_HOME_ID
import com.example.data.WORKSPACE_WORK_ID
import com.example.domain.ReceiptReconciler
import com.example.domain.ReconcileAction
import com.example.domain.ScannedReceipt
import com.example.domain.ScannedReceiptItem
import com.example.domain.ShoppingCategory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReceiptReconcilerTest {

    @Test
    fun matchesFuzzyAndExactReceiptLinesWithoutCollidingAndAddsNewOnes() {
        val now = 1_700_000_000_000L
        val audits = listOf(
            AuditRecordEntity(
                id = 1L,
                sourceItemId = 10L,
                listId = 100L,
                listTitle = "Weekly",
                itemName = "Whole Milk",
                quantity = 1.0,
                unit = "gal",
                category = ShoppingCategory.DAIRY.code,
                shoppedAt = now - 86_400_000L,
                unitPrice = null,
                workspaceId = WORKSPACE_HOME_ID
            ),
            AuditRecordEntity(
                id = 2L,
                sourceItemId = 11L,
                listId = 100L,
                listTitle = "Weekly",
                itemName = "Bananas",
                quantity = 2.0,
                unit = "lb",
                category = ShoppingCategory.PRODUCE.code,
                shoppedAt = now - 2 * 86_400_000L,
                unitPrice = 0.59,
                workspaceId = WORKSPACE_HOME_ID
            )
        )
        val receipt = ScannedReceipt(
            merchantName = "Fresh Market",
            receiptDateIso = "2026-12-30",
            receiptDateMs = now,
            currencyHint = "$",
            subtotal = 12.50,
            tax = 0.50,
            total = 13.00,
            items = listOf(
                ScannedReceiptItem(0, "Organic Whole Milk 1gal", 1.0, "gal", 4.49, 4.49, ShoppingCategory.DAIRY.code),
                ScannedReceiptItem(1, "Bananas", 2.0, "lb", 0.69, 1.38, ShoppingCategory.PRODUCE.code),
                ScannedReceiptItem(2, "Dark Chocolate Bar", 1.0, "pc", 3.99, 3.99, ShoppingCategory.PANTRY.code)
            )
        )

        val matched = ReceiptReconciler.matchItems(receipt, audits)
        assertEquals(3, matched.size)

        val milk = matched.first { it.extracted.id == 0 }
        assertEquals(ReconcileAction.UPDATE_AUDIT, milk.action)
        assertEquals(1L, milk.matchedAudit?.id)

        val bananas = matched.first { it.extracted.id == 1 }
        assertEquals(ReconcileAction.UPDATE_AUDIT, bananas.action)
        assertEquals(2L, bananas.matchedAudit?.id)

        val chocolate = matched.first { it.extracted.id == 2 }
        assertEquals(ReconcileAction.ADD_NEW, chocolate.action)
        assertNull(chocolate.matchedAudit)
    }

    @Test
    fun parsesStructuredReceiptJsonAndDerivesUnitPrice() {
        val service = ReceiptScannerService()
        val json = """
            {
              "merchantName": "Trader Market",
              "receiptDate": "2026-12-28",
              "currencyHint": "$",
              "subtotal": 10.0,
              "tax": 0.8,
              "total": 10.8,
              "items": [
                {
                  "name": "Greek Yogurt",
                  "quantity": 2.0,
                  "unit": "pack",
                  "unitPrice": 3.50,
                  "lineTotal": 7.00,
                  "category": "DAIRY"
                },
                {
                  "name": "Avocado",
                  "quantity": 3.0,
                  "unit": "pc",
                  "lineTotal": 3.00,
                  "category": "PRODUCE"
                }
              ]
            }
        """.trimIndent()
        val validCodes = ShoppingCategory.entries.map { it.code }.toSet()
        val receipt = service.parseReceiptJson(json, validCodes)

        assertEquals("Trader Market", receipt.merchantName)
        assertEquals("2026-12-28", receipt.receiptDateIso)
        assertEquals(10.8, receipt.total ?: 0.0, 0.001)
        assertEquals(2, receipt.items.size)
        assertEquals(3.50, receipt.items[0].unitPrice, 0.001)
        assertEquals(1.00, receipt.items[1].unitPrice, 0.001)
    }

    @Test
    fun reconcileReceiptUpdatesMatchedAuditAndLinkedItemAndInsertsNewInActiveWorkspace() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val settingsRepo = SettingsRepository(context)
            settingsRepo.resetAllSettings()
            val repo = ShoppingRepository(db.shoppingDao(), LocalBackupManager(context), settingsRepo)
            repo.ensureWorkspacesInitialized()
            settingsRepo.setActiveWorkspaceId(WORKSPACE_HOME_ID)

            val listId = db.shoppingDao().insertList(
                ShoppingListEntity(
                    title = "Home Groceries",
                    workspaceId = WORKSPACE_HOME_ID
                )
            )
            val milkItemId = db.shoppingDao().insertItem(
                ShoppingItemEntity(
                    listId = listId,
                    name = "Whole Milk",
                    quantity = 1.0,
                    unit = "gal",
                    category = ShoppingCategory.DAIRY.code,
                    isChecked = true,
                    unitPrice = null
                )
            )
            val milkAuditId = db.shoppingDao().insertAuditRecord(
                AuditRecordEntity(
                    sourceItemId = milkItemId,
                    listId = listId,
                    listTitle = "Home Groceries",
                    itemName = "Whole Milk",
                    quantity = 1.0,
                    unit = "gal",
                    category = ShoppingCategory.DAIRY.code,
                    shoppedAt = System.currentTimeMillis(),
                    unitPrice = null,
                    workspaceId = WORKSPACE_HOME_ID
                )
            )
            val workAuditId = db.shoppingDao().insertAuditRecord(
                AuditRecordEntity(
                    sourceItemId = null,
                    listId = 0L,
                    listTitle = "Work Supplies",
                    itemName = "Whole Milk",
                    quantity = 1.0,
                    unit = "gal",
                    category = ShoppingCategory.DAIRY.code,
                    shoppedAt = System.currentTimeMillis(),
                    unitPrice = 9.99,
                    workspaceId = WORKSPACE_WORK_ID
                )
            )

            val activeAudits = repo.getAuditRecordsForActiveWorkspaceOnce()
            assertEquals(1, activeAudits.size)
            assertEquals(milkAuditId, activeAudits.first().id)

            val receipt = ScannedReceipt(
                merchantName = "Corner Grocer",
                receiptDateIso = "2027-01-01",
                receiptDateMs = System.currentTimeMillis(),
                currencyHint = "$",
                subtotal = 7.98,
                tax = 0.0,
                total = 7.98,
                items = listOf(
                    ScannedReceiptItem(0, "Whole Milk", 1.0, "gal", 4.49, 4.49, ShoppingCategory.DAIRY.code),
                    ScannedReceiptItem(1, "Sourdough Loaf", 1.0, "loaf", 3.49, 3.49, ShoppingCategory.BAKERY.code)
                )
            )
            val matches = ReceiptReconciler.matchItems(receipt, activeAudits)
            val result = repo.reconcileReceipt(receipt.merchantName, receipt.receiptDateMs, matches)

            assertEquals(1, result.updatedCount)
            assertEquals(1, result.addedCount)
            assertEquals(1, result.linkedItemsUpdated)

            val updatedAudit = db.shoppingDao().getAuditRecordById(milkAuditId)
            assertNotNull(updatedAudit)
            assertEquals(4.49, updatedAudit?.unitPrice ?: 0.0, 0.001)

            val updatedItem = db.shoppingDao().getItemsForList(listId).first { it.id == milkItemId }
            assertEquals(4.49, updatedItem.unitPrice ?: 0.0, 0.001)

            // Work workspace audit must remain untouched
            val untouchedWorkAudit = db.shoppingDao().getAuditRecordById(workAuditId)
            assertEquals(9.99, untouchedWorkAudit?.unitPrice ?: 0.0, 0.001)

            val homeAuditsAfter = db.shoppingDao().getAuditRecordsByWorkspaceOnce(WORKSPACE_HOME_ID)
            assertEquals(2, homeAuditsAfter.size)
            assertTrue(homeAuditsAfter.any { it.itemName == "Sourdough Loaf" && it.listTitle == "Corner Grocer" })
        } finally {
            db.close()
        }
    }
}
