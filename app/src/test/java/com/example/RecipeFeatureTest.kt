package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.extractCanonicalUrlFromHtml
import com.example.ai.extractDirectVideoUrlFromHtml
import com.example.ai.extractInstagramEmbedCaption
import com.example.ai.extractInstagramShortcode
import com.example.ai.extractMetaContentFromHtml
import com.example.ai.isGenericPlatformTitle
import com.example.ai.normalizeHttpUrl
import com.example.ai.normalizeYouTubeWatchUrl
import com.example.ai.parseExtractedRecipeJson
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.LocalBackupManager
import com.example.data.SettingsRepository
import com.example.data.ShoppingItemEntity
import com.example.data.ShoppingListEntity
import com.example.data.ShoppingRepository
import com.example.domain.ExtractedRecipeDraft
import com.example.domain.RecipeHelpers
import com.example.domain.RecipeIngredient
import com.example.domain.RecipeJsonCodec
import com.example.domain.RecipeStep
import com.example.domain.SavedRecipe
import com.example.domain.SocialPlatform
import com.example.ui.RecipeExtractUiState
import com.example.ui.RecipesScreenUiState
import com.example.ui.components.CookingModeDialog
import com.example.ui.screens.RecipeDetailScreen
import com.example.ui.screens.RecipesTabContent
import com.example.ui.theme.DayCartTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RecipeFeatureTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var db: AppDatabase
    private lateinit var repository: ShoppingRepository
    private lateinit var backupManager: LocalBackupManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        backupManager = LocalBackupManager.getInstance(context)
        repository = ShoppingRepository(
            dao = db.shoppingDao(),
            backupManager = backupManager,
            settingsRepository = SettingsRepository(context)
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `social share detection and platform inference identify TikTok Reels and YouTube Shorts`() {
        assertTrue(RecipeHelpers.isSocialVideoShare("Check this out https://www.tiktok.com/@chef/video/7123456"))
        assertTrue(RecipeHelpers.isSocialVideoShare("https://www.instagram.com/reel/Cxyz123/"))
        assertTrue(RecipeHelpers.isSocialVideoShare("https://youtube.com/shorts/abcDEF123"))
        assertFalse(RecipeHelpers.isSocialVideoShare("Milk\nEggs\n2 kg Tomatoes"))

        assertEquals(SocialPlatform.TIKTOK, RecipeHelpers.detectSocialPlatform("https://vm.tiktok.com/ZM123/", false))
        assertEquals(SocialPlatform.INSTAGRAM, RecipeHelpers.detectSocialPlatform("https://instagram.com/reel/abc", false))
        assertEquals(SocialPlatform.YOUTUBE, RecipeHelpers.detectSocialPlatform("https://youtu.be/xyz", false))
        assertEquals(SocialPlatform.VIDEO_CLIP, RecipeHelpers.detectSocialPlatform(null, true))
    }

    @Test
    fun `ingredient scaling rounds cleanly across serving multipliers`() {
        assertEquals(3.0, RecipeHelpers.scaleIngredientQuantity(1.5, 2, 4), 0.001)
        assertEquals(0.75, RecipeHelpers.scaleIngredientQuantity(1.5, 4, 2), 0.001)
        assertEquals(300.0, RecipeHelpers.scaleIngredientQuantity(200.0, 2, 3), 0.001)
    }

    @Test
    fun `html metadata parser extracts OpenGraph and recipe ld+json hints`() {
        val html = """
            <html>
              <head>
                <meta property="og:title" content="Creamy Tuscan Pasta &amp; Spinach" />
                <meta property="og:description" content="Boil 250g rigatoni, simmer garlic, sun-dried tomatoes &amp; cream." />
                <script type="application/ld+json">{"@type":"Recipe","recipeIngredient":["250g rigatoni"]}</script>
              </head>
            </html>
        """.trimIndent()
        val parsed = extractMetaContentFromHtml(html)
        assertEquals("Creamy Tuscan Pasta & Spinach", parsed.title)
        assertTrue(parsed.description.contains("250g rigatoni"))
        assertTrue(parsed.jsonLdRecipeSnippet.contains("recipeIngredient"))
    }

    @Test
    fun `structured Gemini JSON parser parses OK recipe and rejects NEEDS_MORE_CONTEXT`() {
        val okJson = """
            {
              "status": "OK",
              "recipeTitle": "Spicy Vodka Rigatoni",
              "summary": "20-minute weeknight tomato cream pasta.",
              "servings": 2,
              "prepTimeMinutes": 5,
              "cookTimeMinutes": 15,
              "ingredients": [
                {"name": "Rigatoni", "quantity": 250, "unit": "grams", "category": "PANTRY", "prepNote": ""},
                {"name": "Heavy cream", "quantity": 0.5, "unit": "cups", "category": "DAIRY", "prepNote": "room temp"}
              ],
              "steps": [
                {"stepNumber": 1, "title": "Boil pasta", "instruction": "Cook rigatoni in salted water.", "durationMinutes": 10},
                {"stepNumber": 2, "title": "Simmer sauce", "instruction": "Stir cream into tomato paste and toss.", "durationMinutes": 5}
              ]
            }
        """.trimIndent()

        val okResult = parseExtractedRecipeJson(
            rawJson = okJson,
            sourceUrl = "https://www.instagram.com/reel/abc",
            sourcePlatform = SocialPlatform.INSTAGRAM,
            sourceCaption = "Caption text",
            mealPlanDay = "Friday"
        )
        assertTrue(okResult.isSuccess)
        val draft = okResult.getOrThrow()
        assertEquals("Spicy Vodka Rigatoni", draft.title)
        assertEquals("Friday", draft.mealPlanDay)
        assertEquals(2, draft.ingredients.size)
        assertEquals("g", draft.ingredients[0].unit)
        assertEquals("cup", draft.ingredients[1].unit)
        assertEquals(2, draft.steps.size)

        val missingJson = """
            {
              "status": "NEEDS_MORE_CONTEXT",
              "errorReason": "The video caption did not list any ingredients.",
              "recipeTitle": "",
              "summary": "",
              "servings": 1,
              "ingredients": [],
              "steps": []
            }
        """.trimIndent()
        val failResult = parseExtractedRecipeJson(
            rawJson = missingJson,
            sourceUrl = "https://www.tiktok.com/@user/video/123",
            sourcePlatform = SocialPlatform.TIKTOK,
            sourceCaption = "",
            mealPlanDay = ""
        )
        assertTrue(failResult.isFailure)
        assertTrue(failResult.exceptionOrNull()?.message?.contains("ingredients") == true)
    }

    @Test
    fun `saving recipe, scaling servings, toggling steps, and adding ingredients to new and existing lists works`() = runBlocking {
        val draft = ExtractedRecipeDraft(
            title = "Garlic Butter Salmon",
            summary = "Pan-seared salmon with lemon garlic butter.",
            sourceUrl = "https://www.tiktok.com/@cook/video/99",
            sourcePlatform = SocialPlatform.TIKTOK,
            sourceCaption = "Sear salmon fillets",
            servings = 2,
            prepTimeMinutes = 5,
            cookTimeMinutes = 12,
            ingredients = listOf(
                RecipeIngredient("ing_1", "Salmon fillets", 2.0, "pcs", "MEAT_SEAFOOD", "skin-on"),
                RecipeIngredient("ing_2", "Garlic", 3.0, "cloves", "PRODUCE", "minced")
            ),
            steps = listOf(
                RecipeStep(1, "Season", "Pat salmon dry and season.", 2),
                RecipeStep(2, "Sear", "Cook 4 minutes per side.", 8)
            ),
            mealPlanDay = "Wednesday"
        )

        val recipeId = repository.saveExtractedRecipe(draft)
        repository.updateRecipeDesiredServings(recipeId, 4)
        repository.toggleRecipeStepCompleted(recipeId, 1)

        val saved = repository.observeRecipe(recipeId).first()!!
        assertEquals(4, saved.desiredServings)
        assertEquals(setOf(1), saved.completedSteps)

        // Add scaled (2x) ingredients to a new shopping list named after recipe
        val createdListId = repository.addRecipeIngredientsToList(
            recipeTitle = saved.title,
            ingredients = saved.ingredients,
            baseServings = saved.baseServings,
            desiredServings = saved.desiredServings,
            targetListId = null,
            customNewListTitle = saved.title
        )
        val createdList = db.shoppingDao().getListWithItemsOnce(createdListId)!!
        assertEquals("Garlic Butter Salmon", createdList.list.title)
        assertEquals(4.0, createdList.items.first { it.name == "Salmon fillets" }.quantity, 0.01)
        assertEquals(6.0, createdList.items.first { it.name == "Garlic" }.quantity, 0.01)

        // Now merge Garlic again into an existing list that already has 2 cloves Garlic unchecked
        val now = System.currentTimeMillis()
        val existingListId = db.shoppingDao().insertListWithItems(
            ShoppingListEntity(title = "Weekend Market", createdAt = now, updatedAt = now),
            listOf(
                ShoppingItemEntity(
                    listId = 0L,
                    name = "Garlic",
                    note = "",
                    quantity = 2.0,
                    unit = "cloves",
                    category = "PRODUCE",
                    sortOrder = 0,
                    createdAt = now
                )
            )
        )
        repository.addRecipeIngredientsToList(
            targetListId = existingListId,
            customNewListTitle = null,
            ingredients = listOf(saved.ingredients[1]),
            baseServings = saved.baseServings,
            desiredServings = saved.desiredServings,
            recipeTitle = saved.title
        )
        val mergedItems = db.shoppingDao().getItemsForList(existingListId)
        assertEquals(1, mergedItems.size)
        assertEquals(8.0, mergedItems.first().quantity, 0.01)
    }

    @Test
    fun `updateRecipeDetails edits metadata ingredients steps and prunes stale completed steps`() = runBlocking {
        val draft = ExtractedRecipeDraft(
            title = "Simple Oats",
            summary = "Warm oats",
            sourceUrl = "https://tiktok.com/@cook/video/11",
            sourcePlatform = SocialPlatform.TIKTOK,
            sourceCaption = "",
            servings = 1,
            prepTimeMinutes = 2,
            cookTimeMinutes = 5,
            ingredients = listOf(
                RecipeIngredient("ing_1", "Oats", 50.0, "g", "PANTRY")
            ),
            steps = listOf(
                RecipeStep(1, "Boil", "Boil water.", 3),
                RecipeStep(2, "Simmer", "Simmer oats.", 5)
            ),
            mealPlanDay = "Monday"
        )
        val recipeId = repository.saveExtractedRecipe(draft)
        repository.toggleRecipeStepCompleted(recipeId, 2)

        repository.updateRecipeDetails(
            recipeId = recipeId,
            title = "Maple Cinnamon Oats",
            summary = "Creamy spiced oatmeal",
            prepTimeMinutes = 4,
            cookTimeMinutes = 8,
            ingredients = listOf(
                RecipeIngredient("ing_1", "Rolled Oats", 75.0, "grams", "PANTRY", "organic"),
                RecipeIngredient("", "Maple Syrup", 1.0, "tablespoons", "PANTRY", "")
            ),
            steps = listOf(
                RecipeStep(99, "Combine & Simmer", "Cook oats with cinnamon and drizzle maple.", 8)
            )
        )

        val updated = repository.observeRecipe(recipeId).first()!!
        assertEquals("Maple Cinnamon Oats", updated.title)
        assertEquals("Creamy spiced oatmeal", updated.summary)
        assertEquals(4, updated.prepTimeMinutes)
        assertEquals(8, updated.cookTimeMinutes)
        assertEquals(2, updated.ingredients.size)
        assertEquals("g", updated.ingredients[0].unit)
        assertEquals("tbsp", updated.ingredients[1].unit)
        assertEquals(1, updated.steps.size)
        assertEquals(1, updated.steps.first().stepNumber)
        // Step 2 no longer exists, so stale completion mark must be pruned
        assertTrue(updated.completedSteps.isEmpty())
    }

    @Test
    fun `addMultiRecipeIngredientsToList scales and consolidates duplicate ingredients into new and existing lists`() = runBlocking {
        val recipeA = SavedRecipe(
            id = 1L,
            title = "Garlic Pasta",
            summary = "",
            sourceUrl = "",
            sourcePlatform = SocialPlatform.TIKTOK,
            sourceCaption = "",
            baseServings = 2,
            desiredServings = 4, // 2x
            prepTimeMinutes = 5,
            cookTimeMinutes = 10,
            mealPlanDay = "Monday",
            ingredients = listOf(
                RecipeIngredient("a1", "Garlic", 2.0, "cloves", "PRODUCE", "minced"),
                RecipeIngredient("a2", "Rigatoni", 200.0, "g", "PANTRY", "")
            ),
            steps = emptyList(),
            completedSteps = emptySet(),
            createdAt = 1L,
            updatedAt = 1L
        )
        val recipeB = SavedRecipe(
            id = 2L,
            title = "Garlic Green Beans",
            summary = "",
            sourceUrl = "",
            sourcePlatform = SocialPlatform.INSTAGRAM,
            sourceCaption = "",
            baseServings = 2,
            desiredServings = 2, // 1x
            prepTimeMinutes = 5,
            cookTimeMinutes = 8,
            mealPlanDay = "Tuesday",
            ingredients = listOf(
                RecipeIngredient("b1", "Garlic", 3.0, "cloves", "PRODUCE", "sliced"),
                RecipeIngredient("b2", "Green beans", 300.0, "g", "PRODUCE", "trimmed")
            ),
            steps = emptyList(),
            completedSteps = emptySet(),
            createdAt = 2L,
            updatedAt = 2L
        )

        val newListId = repository.addMultiRecipeIngredientsToList(
            recipes = listOf(recipeA, recipeB),
            targetListId = null,
            customNewListTitle = "Weeknight Dinners"
        )
        val created = db.shoppingDao().getListWithItemsOnce(newListId)!!
        assertEquals("Weeknight Dinners", created.list.title)
        assertEquals(3, created.items.size)
        val garlicItem = created.items.first { it.name == "Garlic" }
        // (2 * 2x) + (3 * 1x) = 7 cloves consolidated
        assertEquals(7.0, garlicItem.quantity, 0.01)
        assertTrue(garlicItem.note.contains("Garlic Pasta"))
        assertTrue(garlicItem.note.contains("Garlic Green Beans"))
        assertEquals(400.0, created.items.first { it.name == "Rigatoni" }.quantity, 0.01)
        assertEquals(300.0, created.items.first { it.name == "Green beans" }.quantity, 0.01)

        // Merge same two recipes into an existing list already containing 100g Green beans
        val now = System.currentTimeMillis()
        val existingId = db.shoppingDao().insertListWithItems(
            ShoppingListEntity(title = "Weekly Groceries", createdAt = now, updatedAt = now),
            listOf(
                ShoppingItemEntity(
                    listId = 0L,
                    name = "Green beans",
                    note = "",
                    quantity = 100.0,
                    unit = "g",
                    category = "PRODUCE",
                    sortOrder = 0,
                    createdAt = now
                )
            )
        )
        repository.addMultiRecipeIngredientsToList(
            recipes = listOf(recipeA, recipeB),
            targetListId = existingId
        )
        val merged = db.shoppingDao().getItemsForList(existingId)
        assertEquals(3, merged.size)
        assertEquals(400.0, merged.first { it.name == "Green beans" }.quantity, 0.01)
        assertEquals(7.0, merged.first { it.name == "Garlic" }.quantity, 0.01)
    }

    @Test
    fun `backup JSON v6 round-trip preserves saved recipes`() = runBlocking {
        val ingredients = listOf(RecipeIngredient("ing_1", "Oats", 100.0, "g", "PANTRY"))
        val steps = listOf(RecipeStep(1, "Mix", "Combine oats and milk.", 5))
        val encodedJson = backupManager.serializeToJson(
            lists = emptyList(),
            auditRecords = emptyList(),
            notes = emptyList(),
            customCategories = emptyList(),
            templates = emptyList(),
            recipes = listOf(
                com.example.data.RecipeEntity(
                    id = 7L,
                    title = "Overnight Oats",
                    summary = "Easy breakfast prep",
                    sourceUrl = "https://youtube.com/shorts/oats",
                    sourcePlatform = SocialPlatform.YOUTUBE.code,
                    sourceCaption = "",
                    servings = 1,
                    desiredServings = 2,
                    prepTimeMinutes = 5,
                    cookTimeMinutes = 0,
                    mealPlanDay = "Monday",
                    ingredientsJson = RecipeJsonCodec.encodeIngredients(ingredients),
                    stepsJson = RecipeJsonCodec.encodeSteps(steps),
                    completedStepNumbersCsv = "1",
                    createdAt = 1700000000000L,
                    updatedAt = 1700000001000L
                )
            )
        )
        val bundle = backupManager.deserializeBundleFromJson(encodedJson)
        val restoredRecipes = bundle.recipes!!
        assertEquals(1, restoredRecipes.size)
        assertEquals("Overnight Oats", restoredRecipes.first().title)
        assertEquals("Monday", restoredRecipes.first().mealPlanDay)
        assertEquals(2, restoredRecipes.first().desiredServings)
    }

    @Test
    fun `RecipeDetailScreen scales ingredient text and handles step click`() {
        var stepToggled = false
        val recipe = SavedRecipe(
            id = 1L,
            title = "Crispy Tofu Bowl",
            summary = "Crispy sesame tofu over rice",
            sourceUrl = "https://tiktok.com/@cook/video/1",
            sourcePlatform = SocialPlatform.TIKTOK,
            sourceCaption = "",
            baseServings = 2,
            desiredServings = 4,
            prepTimeMinutes = 10,
            cookTimeMinutes = 15,
            mealPlanDay = "Tuesday",
            ingredients = listOf(
                RecipeIngredient("ing_1", "Firm tofu", 200.0, "g", "PRODUCE", "cubed")
            ),
            steps = listOf(
                RecipeStep(1, "Press tofu", "Press tofu dry before cubing.", 10)
            ),
            completedSteps = emptySet(),
            createdAt = 100L,
            updatedAt = 100L
        )

        composeTestRule.setContent {
            DayCartTheme {
                RecipeDetailScreen(
                    recipe = recipe,
                    settings = AppSettings(),
                    targetLists = emptyList(),
                    onBack = {},
                    onAdjustServings = { _, _ -> },
                    onSetMealPlanDay = { _, _ -> },
                    onToggleStepCompleted = { _, _ -> stepToggled = true },
                    onResetProgress = {},
                    onDeleteRecipe = {},
                    onAddIngredientsToList = { _, _, _, _ -> },
                    onOpenShoppingList = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Crispy Tofu Bowl").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recipe_edit_metadata_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recipe_detail_list").performScrollToNode(hasTestTag("recipe_start_cooking_mode"))
        composeTestRule.onNodeWithTag("recipe_start_cooking_mode").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recipe_detail_list").performScrollToNode(hasTestTag("recipe_ingredient_ing_1"))
        composeTestRule.onNodeWithText("400 g").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recipe_detail_list").performScrollToNode(hasTestTag("recipe_step_1"))
        composeTestRule.onNodeWithTag("recipe_step_1").performClick()
        assertTrue(stepToggled)
    }

    @Test
    fun `CookingModeDialog displays step timer controls, ingredient peek, and advances steps`() {
        val completedCalls = mutableListOf<Pair<Int, Boolean>>()
        val recipe = SavedRecipe(
            id = 10L,
            title = "Garlic Pasta",
            summary = "Quick pantry pasta",
            sourceUrl = "",
            sourcePlatform = SocialPlatform.TIKTOK,
            sourceCaption = "",
            baseServings = 2,
            desiredServings = 2,
            prepTimeMinutes = 5,
            cookTimeMinutes = 12,
            mealPlanDay = "Friday",
            ingredients = listOf(
                RecipeIngredient("i1", "Spaghetti", 200.0, "g", "PANTRY", "")
            ),
            steps = listOf(
                RecipeStep(1, "Boil pasta", "Cook in salted boiling water.", 10),
                RecipeStep(2, "Toss sauce", "Mix pasta with garlic oil.", 2)
            ),
            completedSteps = emptySet(),
            createdAt = 100L,
            updatedAt = 100L
        )

        composeTestRule.setContent {
            DayCartTheme {
                CookingModeDialog(
                    recipe = recipe,
                    onSetStepCompleted = { stepNum, done -> completedCalls += stepNum to done },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("cooking_mode_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Step 1 of 2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cooking_timer_display").performScrollTo().assertTextEquals("10:00")
        composeTestRule.onNodeWithTag("cooking_timer_add_minute").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("cooking_timer_display").performScrollTo().assertTextEquals("11:00")

        composeTestRule.onNodeWithTag("cooking_ingredients_toggle").performClick()
        composeTestRule.onNodeWithText("• 200 g Spaghetti").assertIsDisplayed()

        composeTestRule.onNodeWithTag("cooking_next_step").performClick()
        assertEquals(listOf(1 to true), completedCalls)
        composeTestRule.onNodeWithText("Step 2 of 2").assertIsDisplayed()
        composeTestRule.onNodeWithText("Toss sauce").assertIsDisplayed()
    }

    @Test
    fun `RecipesTabContent collapses extractor card when recipes exist and supports multi-select combine`() {
        val r1 = SavedRecipe(
            id = 1L,
            title = "Pasta",
            summary = "",
            sourceUrl = "",
            sourcePlatform = SocialPlatform.TIKTOK,
            sourceCaption = "",
            baseServings = 2,
            desiredServings = 2,
            prepTimeMinutes = 5,
            cookTimeMinutes = 10,
            mealPlanDay = "",
            ingredients = listOf(RecipeIngredient("1", "Pasta", 200.0, "g", "PANTRY")),
            steps = emptyList(),
            completedSteps = emptySet(),
            createdAt = 1L,
            updatedAt = 1L
        )
        val r2 = r1.copy(id = 2L, title = "Salad")

        composeTestRule.setContent {
            DayCartTheme {
                RecipesTabContent(
                    uiState = RecipesScreenUiState(recipes = listOf(r1, r2)),
                    totalRecipeCount = 2,
                    settings = AppSettings(),
                    isDark = false,
                    pendingUrl = null,
                    pendingVideoUri = null,
                    selectedVideoInfo = null,
                    onConsumePendingInputs = {},
                    onVideoPicked = {},
                    onExtractRecipe = { _, _, _, _ -> },
                    onDismissExtractFeedback = {},
                    onSelectDayFilter = {},
                    onOpenRecipe = {},
                    onQuickShopRecipe = { _, _ -> },
                    onDeleteRecipe = {}
                )
            }
        }

        // Extractor starts collapsed when recipes exist, toggle expands and collapses it
        composeTestRule.onNodeWithTag("recipe_extractor_toggle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recipe_url_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("recipe_extractor_toggle").performClick()
        composeTestRule.onNodeWithTag("recipe_url_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recipe_extractor_toggle").performClick()

        // Multi-select Combine mode
        composeTestRule.onNodeWithTag("recipes_lazy_list").performScrollToNode(hasTestTag("recipes_toggle_multi_select"))
        composeTestRule.onNodeWithTag("recipes_toggle_multi_select").performClick()
        composeTestRule.onNodeWithTag("recipes_lazy_list").performScrollToNode(hasTestTag("recipe_card_1"))
        composeTestRule.onNodeWithTag("recipe_card_1").performClick()
        composeTestRule.onNodeWithTag("recipes_lazy_list").performScrollToNode(hasTestTag("recipe_card_2"))
        composeTestRule.onNodeWithTag("recipe_card_2").performClick()
        composeTestRule.onNodeWithTag("recipes_lazy_list").performScrollToNode(hasTestTag("recipes_combine_shop_button"))
        composeTestRule.onNodeWithText("2 recipes selected").assertIsDisplayed()
        composeTestRule.onNodeWithText("Combine 2 Recipes to List").assertIsDisplayed()
    }

    @Test
    fun `instagram helpers normalize urls extract shortcodes filter generic titles and parse embed captions`() {
        assertEquals("https://instagram.com/share/Dw25zCM06", normalizeHttpUrl("instagram.com/share/Dw25zCM06"))
        assertEquals("ABC123_-x", extractInstagramShortcode("https://www.instagram.com/reel/ABC123_-x/?igsh=xyz"))
        assertEquals("POST99", extractInstagramShortcode("https://www.instagram.com/p/POST99/"))
        assertEquals(null, extractInstagramShortcode("https://www.instagram.com/share/Dw25zCM06"))

        assertTrue(isGenericPlatformTitle("Instagram", SocialPlatform.INSTAGRAM))
        assertTrue(isGenericPlatformTitle("Login • Instagram", SocialPlatform.INSTAGRAM))
        assertFalse(isGenericPlatformTitle("15-Min Garlic Butter Noodles", SocialPlatform.INSTAGRAM))

        val embedHtml = """
            <html>
              <head>
                <title>Instagram</title>
                <link rel="canonical" href="https://www.instagram.com/reel/Dw25zCM06/" />
              </head>
              <body>
                <div class="Caption">
                  <a class="CaptionUsername">@chef_demo</a>
                  Garlic Butter Noodles &#x1F9C4;<br/>
                  &frac12; lb noodles, 3 cloves garlic, 2 tbsp butter &amp; soy sauce.
                  <div class="CaptionComments">View all 123 comments</div>
                </div>
              </body>
            </html>
        """.trimIndent()
        assertEquals("https://www.instagram.com/reel/Dw25zCM06/", extractCanonicalUrlFromHtml(embedHtml))
        val parsedEmbed = extractInstagramEmbedCaption(embedHtml)
        assertEquals("", parsedEmbed.title)
        assertEquals("@chef_demo", parsedEmbed.author)
        assertTrue(parsedEmbed.description.contains("Garlic Butter Noodles"))
        assertTrue(parsedEmbed.description.contains("1/2 lb noodles"))
        assertFalse(parsedEmbed.description.contains("View all 123 comments"))
        assertTrue(parsedEmbed.hasUsableRecipeContext())

        val jsonFallbackHtml = """
            <html>
              <script>{"edge_media_to_caption":{"edges":[{"node":{"text":"Crispy Tofu Bowl:\n- 200g firm tofu\n- 2 tbsp soy sauce\n- 1 cup rice"}}]}}</script>
            </html>
        """.trimIndent()
        val parsedJson = extractInstagramEmbedCaption(jsonFallbackHtml)
        assertTrue(parsedJson.description.contains("200g firm tofu"))
        assertTrue(parsedJson.hasUsableRecipeContext())
    }

    @Test
    fun `recipes tab auto-expands caption input when link extraction fails`() {
        composeTestRule.setContent {
            DayCartTheme(dynamicColor = false) {
                RecipesTabContent(
                    uiState = RecipesScreenUiState(
                        extractUiState = RecipeExtractUiState.Error(
                            "Instagram did not expose this post's public caption or ingredients."
                        )
                    ),
                    totalRecipeCount = 0,
                    settings = AppSettings(),
                    isDark = true,
                    pendingUrl = "https://www.instagram.com/share/Dw25zCM06",
                    pendingVideoUri = null,
                    selectedVideoInfo = null,
                    onConsumePendingInputs = {},
                    onVideoPicked = {},
                    onExtractRecipe = { _, _, _, _ -> },
                    onDismissExtractFeedback = {},
                    onSelectDayFilter = {},
                    onOpenRecipe = {},
                    onQuickShopRecipe = { _, _ -> },
                    onDeleteRecipe = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recipe_caption_input").assertIsDisplayed()
    }

    @Test
    fun `youtube watch normalizer and direct video url extractor parse valid video sources`() {
        assertEquals(
            "https://www.youtube.com/watch?v=abcDEF12345",
            normalizeYouTubeWatchUrl("https://youtube.com/shorts/abcDEF12345?feature=share")
        )
        assertEquals(
            "https://www.youtube.com/watch?v=xyz98765432",
            normalizeYouTubeWatchUrl("https://youtu.be/xyz98765432")
        )
        assertEquals(
            "https://www.youtube.com/watch?v=vid12345678",
            normalizeYouTubeWatchUrl("https://www.youtube.com/watch?t=12s&v=vid12345678")
        )
        assertEquals(null, normalizeYouTubeWatchUrl("https://www.instagram.com/reel/abc123/"))

        val ogVideoHtml = """
            <meta property="og:video:secure_url" content="https://scontent.cdninstagram.com/v/t50/recipe.mp4?token=1&amp;sig=2" />
        """.trimIndent()
        assertEquals(
            "https://scontent.cdninstagram.com/v/t50/recipe.mp4?token=1&sig=2",
            extractDirectVideoUrlFromHtml(ogVideoHtml)
        )

        val jsonVideoHtml = """
            <script>{"video_url":"https:\/\/scontent.cdninstagram.com\/clip.mp4?oh=abc\u0026oe=def"}</script>
        """.trimIndent()
        assertEquals(
            "https://scontent.cdninstagram.com/clip.mp4?oh=abc&oe=def",
            extractDirectVideoUrlFromHtml(jsonVideoHtml)
        )

        val nonVideoOgHtml = """
            <meta property="og:video" content="https://www.instagram.com/reel/abc123/" />
        """.trimIndent()
        assertEquals("", extractDirectVideoUrlFromHtml(nonVideoOgHtml))

        val parsed = extractInstagramEmbedCaption(ogVideoHtml)
        assertEquals(
            "https://scontent.cdninstagram.com/v/t50/recipe.mp4?token=1&sig=2",
            parsed.videoUrl
        )
    }
}
