package com.se114.recipeandmealplanner.feature

import com.se114.recipeandmealplanner.MainDispatcherRule
import com.se114.recipeandmealplanner.core.ai.SuggestionErrorType
import com.se114.recipeandmealplanner.core.ai.SuggestionException
import com.se114.recipeandmealplanner.core.ai.fake.FakeMealSuggestionRepository
import com.se114.recipeandmealplanner.core.data.fake.FakeRecipeRepository
import com.se114.recipeandmealplanner.core.data.fake.FakeShoppingRepository
import com.se114.recipeandmealplanner.core.ui.state.UiState
import com.se114.recipeandmealplanner.feature.suggest.SuggestViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SuggestViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun viewModel(
        suggestions: FakeMealSuggestionRepository = FakeMealSuggestionRepository(),
        recipes: FakeRecipeRepository = FakeRecipeRepository(
            initialFavorites = FakeRecipeRepository.defaultSampleRecipes().take(2)
        ),
        shopping: FakeShoppingRepository = FakeShoppingRepository()
    ) = SuggestViewModel(suggestions, recipes, shopping)

    @Test
    fun request_carriesHomeCountry() = runTest {
        val suggestions = FakeMealSuggestionRepository()
        val vm = SuggestViewModel(
            suggestions, FakeRecipeRepository(), FakeShoppingRepository(), homeCountry = "Việt Nam"
        )
        vm.onPreferenceChange("món nước")
        vm.suggest()
        advanceUntilIdle()

        assertEquals("Việt Nam", suggestions.requests.single().homeCountry)
    }

    @Test
    fun startsIdle_thenShowsSuggestions() = runTest {
        val suggestions = FakeMealSuggestionRepository()
        val vm = viewModel(suggestions = suggestions)
        assertNull(vm.uiState.value)

        vm.onPreferenceChange("  món gà  ")
        vm.suggest()
        assertTrue(vm.uiState.value is UiState.Loading)
        advanceUntilIdle()

        val data = (vm.uiState.value as UiState.Success).data
        assertEquals("Gà sốt teriyaki", data.first().dishName)
        assertEquals(FakeMealSuggestionRepository.FAKE_MODEL, vm.modelUsed.value)
        val request = suggestions.requests.single()
        assertEquals("món gà", request.preference)
        assertEquals(2, request.favoriteDishes.size)
        assertEquals(listOf("Ức gà", "Tỏi"), request.shoppingItems)
    }

    @Test
    fun turningOffContext_sendsOnlyPreference() = runTest {
        val suggestions = FakeMealSuggestionRepository()
        val vm = viewModel(suggestions = suggestions)

        vm.onPreferenceChange("bún")
        vm.onUseFavoritesChange(false)
        vm.onUseShoppingListChange(false)
        vm.suggest()
        advanceUntilIdle()

        val request = suggestions.requests.single()
        assertTrue(request.favoriteDishes.isEmpty())
        assertTrue(request.shoppingItems.isEmpty())
    }

    @Test
    fun noInputAtAll_showsEmptyHint_andDoesNotCallAi() = runTest {
        val suggestions = FakeMealSuggestionRepository()
        val vm = viewModel(
            suggestions = suggestions,
            recipes = FakeRecipeRepository(),
            shopping = FakeShoppingRepository(initialItems = emptyList())
        )
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.canSuggest.collect {}
        }
        advanceUntilIdle()
        assertFalse(vm.canSuggest.value)

        vm.suggest()
        advanceUntilIdle()

        assertTrue(vm.uiState.value is UiState.Empty)
        assertTrue(suggestions.requests.isEmpty())

        vm.onPreferenceChange("phở")
        advanceUntilIdle()
        assertTrue(vm.canSuggest.value)
        job.cancel()
    }

    @Test
    fun error_thenRetry_succeeds() = runTest {
        val suggestions = FakeMealSuggestionRepository().apply { shouldFailNextRequest = true }
        val vm = viewModel(suggestions = suggestions)

        vm.onPreferenceChange("gà")
        vm.suggest()
        advanceUntilIdle()
        assertTrue(vm.uiState.value is UiState.Error)

        vm.retry()
        advanceUntilIdle()
        assertTrue(vm.uiState.value is UiState.Success)
    }

    @Test
    fun emptyResult_showsEmptyState() = runTest {
        val vm = viewModel(suggestions = FakeMealSuggestionRepository(suggestions = emptyList()))

        vm.onPreferenceChange("gà")
        vm.suggest()
        advanceUntilIdle()

        assertTrue(vm.uiState.value is UiState.Empty)
    }

    @Test
    fun addMissingIngredients_addsOnce_andShowsMessage() = runTest {
        val shopping = FakeShoppingRepository(initialItems = emptyList())
        val vm = viewModel(shopping = shopping)
        vm.onPreferenceChange("gà")
        vm.suggest()
        advanceUntilIdle()
        val teriyaki = (vm.uiState.value as UiState.Success).data.first()

        vm.addMissingIngredientsToShoppingList(teriyaki)
        advanceUntilIdle()
        vm.addMissingIngredientsToShoppingList(teriyaki)
        advanceUntilIdle()

        val items = shopping.observeAllItems().first()
        assertEquals(setOf("Nước tương", "Mật ong"), items.map { it.name }.toSet())
        assertEquals(2, items.size)
        assertTrue(items.all { it.recipeName == "Gà sốt teriyaki" })
        assertTrue(teriyaki.dishName in vm.addedToShopping.value)
        assertNotNull(vm.message.value)

        vm.onMessageShown()
        assertNull(vm.message.value)
    }

    @Test
    fun contextCounts_followFavoritesAndShoppingList() = runTest {
        val vm = viewModel()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.context.collect {}
        }
        advanceUntilIdle()

        assertEquals(2, vm.context.value.favoriteCount)
        assertEquals(2, vm.context.value.shoppingItemCount)
        job.cancel()
    }

    @Test
    fun rateLimited_showsNotice_locksButtonWithCountdown_thenUnlocks() = runTest {
        val suggestions = FakeMealSuggestionRepository().apply {
            nextError = SuggestionException(
                "Đã vượt giới hạn",
                SuggestionErrorType.RATE_LIMITED,
                retryAfterSeconds = 3
            )
        }
        val vm = viewModel(suggestions = suggestions)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.canSuggest.collect {}
        }
        vm.onPreferenceChange("gà")
        vm.suggest()
        runCurrent()

        assertTrue(vm.uiState.value is UiState.Error)
        assertEquals(SuggestionErrorType.RATE_LIMITED, vm.error.value?.type)
        assertEquals(3, vm.cooldownSeconds.value)
        assertFalse(vm.canSuggest.value)

        // Bấm lại khi còn phải chờ: không gọi AI, chỉ nhắc số giây còn lại.
        vm.suggest()
        runCurrent()
        assertEquals(1, suggestions.requests.size)
        assertEquals("Vui lòng đợi 3 giây nữa rồi thử lại.", vm.message.value)

        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(2, vm.cooldownSeconds.value)

        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(0, vm.cooldownSeconds.value)
        assertTrue(vm.canSuggest.value)

        vm.retry()
        advanceUntilIdle()
        assertTrue(vm.uiState.value is UiState.Success)
        assertNull(vm.error.value)
        assertEquals(2, suggestions.requests.size)
        job.cancel()
    }

    @Test
    fun rateLimitedWithoutDelay_usesDefaultCountdown() = runTest {
        val suggestions = FakeMealSuggestionRepository().apply {
            nextError = SuggestionException("Đã vượt giới hạn", SuggestionErrorType.RATE_LIMITED)
        }
        val vm = viewModel(suggestions = suggestions)
        vm.onPreferenceChange("gà")
        vm.suggest()
        runCurrent()

        assertEquals(30, vm.cooldownSeconds.value)
    }

    @Test
    fun otherErrors_keepTheirType_andDoNotStartCountdown() = runTest {
        val suggestions = FakeMealSuggestionRepository().apply {
            nextError = SuggestionException("Sai key", SuggestionErrorType.CONFIG)
        }
        val vm = viewModel(suggestions = suggestions)
        vm.onPreferenceChange("gà")
        vm.suggest()
        advanceUntilIdle()

        assertEquals(SuggestionErrorType.CONFIG, vm.error.value?.type)
        assertNull(vm.modelUsed.value)
        assertEquals("Sai key", vm.error.value?.message)
        assertEquals(0, vm.cooldownSeconds.value)
    }
}
