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

    @Test
    fun matchListItemsPrefersUnpricedAndApplyReceiptToListInsertsPricesAndSyncsAudit() = runBlocking {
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
                ShoppingListEntity(title = "Weekend Run", workspaceId = WORKSPACE_HOME_ID)
            )
            val milkId = db.shoppingDao().insertItem(
                ShoppingItemEntity(
                    listId = listId,
                    name = "Whole Milk",
                    quantity = 1.0,
                    unit = "gal",
                    category = ShoppingCategory.DAIRY.code,
                    isChecked = false,
                    sortOrder = 0,
                    unitPrice = null
                )
            )
            val eggsId = db.shoppingDao().insertItem(
                ShoppingItemEntity(
                    listId = listId,
                    name = "Large Eggs",
                    quantity = 1.0,
                    unit = "pack",
                    category = ShoppingCategory.DAIRY.code,
                    isChecked = true,
                    sortOrder = 1,
                    unitPrice = 3.00
                )
            )
            db.shoppingDao().insertAuditRecord(
                AuditRecordEntity(
                    sourceItemId = eggsId,
                    listId = listId,
                    listTitle = "Weekend Run",
                    itemName = "Large Eggs",
                    quantity = 1.0,
                    unit = "pack",
                    category = ShoppingCategory.DAIRY.code,
                    shoppedAt = System.currentTimeMillis(),
                    unitPrice = 3.00,
                    workspaceId = WORKSPACE_HOME_ID
                )
            )

            val listItems = repo.getListItemsOnce(listId)
            val receipt = ScannedReceipt(
                merchantName = "Neighborhood Mart",
                receiptDateIso = "2027-01-02",
                receiptDateMs = System.currentTimeMillis(),
                currencyHint = "$",
                subtotal = 12.27,
                tax = 0.0,
                total = 12.27,
                items = listOf(
                    ScannedReceiptItem(0, "Organic Whole Milk 1gal", 1.0, "gal", 4.79, 4.79, ShoppingCategory.DAIRY.code),
                    ScannedReceiptItem(1, "Large Eggs 12ct", 1.0, "pack", 3.49, 3.49, ShoppingCategory.DAIRY.code),
                    ScannedReceiptItem(2, "Salsa Jar", 1.0, "jar", 3.99, 3.99, ShoppingCategory.PANTRY.code)
                )
            )

            val matched = ReceiptReconciler.matchListItems(receipt, listItems)
            assertEquals(com.example.domain.ListReconcileAction.UPDATE_ITEM, matched[0].action)
            assertEquals(milkId, matched[0].matchedItem?.id)
            assertEquals(com.example.domain.ListReconcileAction.UPDATE_ITEM, matched[1].action)
            assertEquals(eggsId, matched[1].matchedItem?.id)
            assertEquals(com.example.domain.ListReconcileAction.ADD_NEW, matched[2].action)

            // First test price-only mode (unchecked milk stays unchecked and creates no audit entry)
            val priceOnlyResult = repo.applyReceiptToList(
                listId = listId,
                receiptDateMs = receipt.receiptDateMs,
                items = listOf(matched[0]),
                markMatchedAsChecked = false
            )
            assertEquals(1, priceOnlyResult.updatedCount)
            assertEquals(0, priceOnlyResult.checkedCount)
            val milkAfterPriceOnly = repo.getListItemsOnce(listId).first { it.id == milkId }
            assertEquals(false, milkAfterPriceOnly.isChecked)
            assertEquals(4.79, milkAfterPriceOnly.unitPrice ?: 0.0, 0.001)
            assertEquals(1, db.shoppingDao().getAuditRecordsByWorkspaceOnce(WORKSPACE_HOME_ID).size)

            // Now apply all with markMatchedAsChecked = true
            val fullResult = repo.applyReceiptToList(
                listId = listId,
                receiptDateMs = receipt.receiptDateMs,
                items = matched,
                markMatchedAsChecked = true
            )
            assertEquals(2, fullResult.updatedCount)
            assertEquals(1, fullResult.addedCount)
            assertEquals(1, fullResult.checkedCount)

            val finalItems = repo.getListItemsOnce(listId)
            assertEquals(3, finalItems.size)
            val milkFinal = finalItems.first { it.id == milkId }
            assertTrue(milkFinal.isChecked)
            assertEquals(4.79, milkFinal.unitPrice ?: 0.0, 0.001)

            val eggsFinal = finalItems.first { it.id == eggsId }
            assertEquals(3.49, eggsFinal.unitPrice ?: 0.0, 0.001)

            val salsaFinal = finalItems.first { it.name == "Salsa Jar" }
            assertTrue(salsaFinal.isChecked)
            assertEquals(3.99, salsaFinal.unitPrice ?: 0.0, 0.001)

            val audits = db.shoppingDao().getAuditRecordsByWorkspaceOnce(WORKSPACE_HOME_ID)
            assertEquals(3, audits.size)
            assertEquals(4.79, audits.first { it.sourceItemId == milkId }.unitPrice ?: 0.0, 0.001)
            assertEquals(3.49, audits.first { it.sourceItemId == eggsId }.unitPrice ?: 0.0, 0.001)
            assertEquals(3.99, audits.first { it.sourceItemId == salsaFinal.id }.unitPrice ?: 0.0, 0.001)
        } finally {
            db.close()
        }
    }

    @Test
    fun priceChangeAlertsDetectIncreaseDecreaseSameAndExcludeCurrentEntry() {
        val now = 1_700_000_000_000L
        val day = 86_400_000L
        val audits = listOf(
            // Older milk buy ($4.00)
            AuditRecordEntity(
                id = 10L, sourceItemId = 101L, listId = 1L, listTitle = "Old Trip",
                itemName = "Whole Milk", quantity = 1.0, unit = "gal",
                category = ShoppingCategory.DAIRY.code, shoppedAt = now - 20 * day,
                unitPrice = 4.00, workspaceId = WORKSPACE_HOME_ID
            ),
            // Most recent milk buy ($4.50) — excluded when matching id=11 or sourceItemId=102
            AuditRecordEntity(
                id = 11L, sourceItemId = 102L, listId = 2L, listTitle = "This Trip",
                itemName = "Whole Milk", quantity = 1.0, unit = "gal",
                category = ShoppingCategory.DAIRY.code, shoppedAt = now - 1 * day,
                unitPrice = 4.50, workspaceId = WORKSPACE_HOME_ID
            ),
            // Eggs ($5.00 last time)
            AuditRecordEntity(
                id = 12L, sourceItemId = 103L, listId = 1L, listTitle = "Last Week",
                itemName = "Large Eggs", quantity = 1.0, unit = "pack",
                category = ShoppingCategory.DAIRY.code, shoppedAt = now - 7 * day,
                unitPrice = 5.00, workspaceId = WORKSPACE_HOME_ID
            ),
            // Bread ($3.50 last time)
            AuditRecordEntity(
                id = 13L, sourceItemId = 104L, listId = 1L, listTitle = "Last Week",
                itemName = "Sourdough Bread", quantity = 1.0, unit = "loaf",
                category = ShoppingCategory.BAKERY.code, shoppedAt = now - 7 * day,
                unitPrice = 3.50, workspaceId = WORKSPACE_HOME_ID
            )
        )

        // Increase vs prior trip ($4.50 vs $4.00 when excluding current audit id=11)
        val milkUp = ReceiptReconciler.findLastPriceComparison(
            itemName = "Whole Milk",
            currentUnitPrice = 4.50,
            existingAudits = audits,
            excludeAuditId = 11L
        )
        assertNotNull(milkUp)
        assertTrue(milkUp!!.isIncrease)
        assertEquals(4.00, milkUp.previousPrice, 0.001)
        assertEquals(0.50, milkUp.deltaAmount, 0.001)
        assertEquals(12.5, milkUp.percentChange, 0.1)

        // Same exclusion works via sourceItemId for list scanning
        val milkBySource = ReceiptReconciler.findLastPriceComparison(
            itemName = "Whole Milk",
            currentUnitPrice = 4.50,
            existingAudits = audits,
            excludeSourceItemId = 102L
        )
        assertNotNull(milkBySource)
        assertEquals(4.00, milkBySource!!.previousPrice, 0.001)

        // Decrease ($4.25 vs $5.00)
        val eggsDown = ReceiptReconciler.findLastPriceComparison(
            itemName = "Large Eggs 12ct",
            currentUnitPrice = 4.25,
            existingAudits = audits
        )
        assertNotNull(eggsDown)
        assertTrue(eggsDown!!.isDecrease)
        assertEquals(-0.75, eggsDown.deltaAmount, 0.001)

        // Same price ($3.50 vs $3.50)
        val breadSame = ReceiptReconciler.findLastPriceComparison(
            itemName = "Sourdough Bread",
            currentUnitPrice = 3.50,
            existingAudits = audits
        )
        assertNotNull(breadSame)
        assertEquals(false, breadSame!!.isSignificantChange)

        // matchListItems populates priceComparison from recentAudits
        val receipt = ScannedReceipt(
            merchantName = "Market",
            receiptDateIso = "2027-01-02",
            receiptDateMs = now,
            currencyHint = "$",
            subtotal = 12.25,
            tax = 0.0,
            total = 12.25,
            items = listOf(
                ScannedReceiptItem(0, "Large Eggs", 1.0, "pack", 4.25, 4.25, ShoppingCategory.DAIRY.code)
            )
        )
        val listItems = listOf(
            ShoppingItemEntity(
                id = 999L, listId = 50L, name = "Large Eggs",
                quantity = 1.0, unit = "pack", category = ShoppingCategory.DAIRY.code
            )
        )
        val listMatches = ReceiptReconciler.matchListItems(receipt, listItems, audits)
        assertNotNull(listMatches.first().priceComparison)
        assertTrue(listMatches.first().priceComparison!!.isDecrease)
    }
}
