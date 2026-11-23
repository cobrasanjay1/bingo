package com.android.bingo

import com.android.bingo.ui.GameScreenState
import com.android.bingo.ui.GameViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testInitialStateAndSettingsUpdate() {
        val viewModel = GameViewModel()
        assertEquals("Player", viewModel.uiState.value.playerName)
        assertEquals("Player", viewModel.uiState.value.resolvedName)
        assertEquals(1, viewModel.uiState.value.botCount)
        assertTrue(viewModel.uiState.value.includeDiagonals)

        viewModel.updatePlayerName("Alice")
        assertEquals("Alice", viewModel.uiState.value.playerName)

        viewModel.updateBotCount(2)
        assertEquals(2, viewModel.uiState.value.botCount)

        viewModel.toggleDiagonals(false)
        assertFalse(viewModel.uiState.value.includeDiagonals)
    }

    @Test
    fun testGoToCardSetupAndStartGame() {
        val viewModel = GameViewModel()
        viewModel.updatePlayerName("Bob")
        viewModel.updateBotCount(2)
        viewModel.goToCardSetup()

        assertEquals(GameScreenState.CARD_SETUP, viewModel.uiState.value.screenState)

        viewModel.startGame()

        assertEquals(GameScreenState.PLAYING, viewModel.uiState.value.screenState)
        assertEquals(3, viewModel.uiState.value.players.size) // 1 human + 2 bots
        assertEquals("Bob", viewModel.uiState.value.players[0].name)
        assertFalse(viewModel.uiState.value.players[0].isBot)
        assertTrue(viewModel.uiState.value.players[1].isBot)
        assertTrue(viewModel.uiState.value.players[2].isBot)
    }

    @Test
    fun testCallingNumbersUpdatesState() {
        val viewModel = GameViewModel()
        viewModel.startGame()

        val initialHistorySize = viewModel.uiState.value.callHistory.size
        val numberToCall = viewModel.uiState.value.uncalledNumbers.first()

        viewModel.callNumber(numberToCall)

        assertTrue(viewModel.uiState.value.callHistory.contains(numberToCall))
        assertEquals(initialHistorySize + 1, viewModel.uiState.value.callHistory.size)
    }

    @Test
    fun testWinningGameTransitionsToFinishedState() {
        val viewModel = GameViewModel()
        viewModel.goToCardSetup()
        viewModel.startGame()

        for (num in 1..25) {
            if (viewModel.uiState.value.screenState == GameScreenState.FINISHED) break
            val uncalled = viewModel.uiState.value.uncalledNumbers
            if (uncalled.contains(num)) {
                viewModel.callNumber(num)
            }
        }

        assertEquals(GameScreenState.FINISHED, viewModel.uiState.value.screenState)
        assertTrue(viewModel.uiState.value.winners.isNotEmpty())
    }

    @Test
    fun lockingTheCardAgainstBotsStartsTheGame() {
        val viewModel = GameViewModel()
        viewModel.goToCardSetup()
        viewModel.lockCardAndReturnToLobby()
        assertEquals(GameScreenState.PLAYING, viewModel.uiState.value.screenState)
    }

    @Test
    fun backFromCardSetupAgainstBotsGoesHome() {
        val viewModel = GameViewModel()
        viewModel.goToCardSetup()
        viewModel.backFromCardSetup()
        assertEquals(GameScreenState.HOME, viewModel.uiState.value.screenState)
    }

    @Test
    fun localMatchRanksEveryPlayerExactlyOnceAndNeverEndsAtTheFirstBingo() {
        val viewModel = GameViewModel()
        viewModel.goToCardSetup()
        viewModel.startGame()
        val playerCount = viewModel.uiState.value.players.size

        var sawPlayingWithAWinner = false
        for (num in 1..25) {
            val state = viewModel.uiState.value
            if (state.screenState == GameScreenState.FINISHED) break
            if (state.winners.isNotEmpty() && state.screenState == GameScreenState.PLAYING) sawPlayingWithAWinner = true
            if (num in state.uncalledNumbers) viewModel.callNumber(num)
        }

        val state = viewModel.uiState.value
        assertEquals(GameScreenState.FINISHED, state.screenState)
        val ids = state.winners.map { it.id }
        assertEquals(playerCount, ids.size)
        assertEquals(playerCount, ids.toSet().size)
        // With more than two players the match keeps going after the first position is secured.
        if (playerCount > 2) assertTrue(sawPlayingWithAWinner)
    }

    // ---- back navigation: always the PREVIOUS screen, never straight to Home ----

    @Test
    fun createRoomDefaultsToTwoPlayers() {
        assertEquals(2, GameViewModel().uiState.value.maxPlayers)
    }

    @Test
    fun backFromCreateJoinAndSettingsGoesHome() {
        val vm = GameViewModel()
        vm.goToCreateRoom(); vm.navigateBack()
        assertEquals(GameScreenState.HOME, vm.uiState.value.screenState)
        vm.goToJoinRoom(); vm.navigateBack()
        assertEquals(GameScreenState.HOME, vm.uiState.value.screenState)
        vm.goToSettings(); vm.navigateBack()
        assertEquals(GameScreenState.HOME, vm.uiState.value.screenState)
    }

    @Test
    fun localMatchBackStepsThroughCardSetupAndCreateRoomInsteadOfJumpingHome() {
        val vm = GameViewModel()
        vm.goToCreateRoom()
        vm.selectGameMode(com.android.bingo.ui.GameMode.LOCAL_BOTS)
        vm.goToCardSetup()
        assertEquals(GameScreenState.CARD_SETUP, vm.uiState.value.screenState)

        vm.startGame()
        assertEquals(GameScreenState.PLAYING, vm.uiState.value.screenState)

        vm.navigateBack() // in the match -> card setup
        assertEquals(GameScreenState.CARD_SETUP, vm.uiState.value.screenState)
        assertTrue(vm.uiState.value.callHistory.isEmpty())

        vm.navigateBack() // card setup -> the screen the match was started from
        assertEquals(GameScreenState.CREATE_ROOM, vm.uiState.value.screenState)

        vm.navigateBack() // create room -> home
        assertEquals(GameScreenState.HOME, vm.uiState.value.screenState)
    }

    @Test
    fun localMatchKeepsEveryPlayersCardAndTheCallOrderForTheComparison() {
        val vm = GameViewModel()
        vm.goToCardSetup()
        vm.startGame()
        for (num in 1..25) {
            val state = vm.uiState.value
            if (state.screenState == GameScreenState.FINISHED) break
            if (num in state.uncalledNumbers) vm.callNumber(num)
        }
        val state = vm.uiState.value
        assertEquals(GameScreenState.FINISHED, state.screenState)
        assertTrue(state.players.all { it.card.cells.size == 25 && it.card.cells.toSet() == (1..25).toSet() })
        assertEquals(state.callHistory.toSet().size, state.callHistory.size) // each number cut once, in a definite order
    }
}
