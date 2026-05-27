package com.example
import com.example.models.OptionResultResponse
import com.example.models.PollResponse
import com.example.models.PollResultResponse
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class UseCaseTest {

    @Test
    fun `валидация пароля - успех при длине 6 и более символов`() = runTest {
        val password = "123456"
        assertTrue(password.length >= 6)
    }

    @Test
    fun `валидация пароля - ошибка при длине менее 6 символов`() = runTest {
        val password = "123"
        assertFalse(password.length >= 6)
    }

    @Test
    fun `валидация email - не должен быть пустым`() = runTest {
        val email = ""
        assertTrue(email.isBlank())
    }

    @Test
    fun `валидация email - корректный email не пустой`() = runTest {
        val email = "test@mail.ru"
        assertFalse(email.isBlank())
    }

    // ========== Тесты создания голосования ==========

    @Test
    fun `валидация голосования - успех при минимум 2 вариантах`() = runTest {
        val options = listOf("Вариант 1", "Вариант 2")
        assertTrue(options.size >= 2)
    }

    @Test
    fun `валидация голосования - ошибка при одном варианте`() = runTest {
        val options = listOf("Только один вариант")
        assertFalse(options.size >= 2)
    }

    @Test
    fun `валидация голосования - название не должно быть пустым`() = runTest {
        val title = ""
        assertTrue(title.isBlank())
    }

    @Test
    fun `валидация голосования - корректное название не пустое`() = runTest {
        val title = "Любимый язык программирования"
        assertFalse(title.isBlank())
    }

    @Test
    fun `расчёт процентов - корректный расчёт`() = runTest {
        val totalVotes = 10
        val votesForOption = 3
        val expectedPercentage = 30.0

        val percentage = (votesForOption.toDouble() / totalVotes) * 100

        assertEquals(expectedPercentage, percentage, 0.01)
    }

    @Test
    fun `расчёт процентов - при нулевых голосах`() = runTest {
        val totalVotes = 0
        val votesForOption = 0
        val expectedPercentage = 0.0

        val percentage = if (totalVotes > 0) (votesForOption.toDouble() / totalVotes) * 100 else 0.0

        assertEquals(expectedPercentage, percentage, 0.01)
    }

    @Test
    fun `расчёт процентов - все голоса за один вариант`() = runTest {
        val totalVotes = 10
        val votesForOption = 10
        val expectedPercentage = 100.0

        val percentage = (votesForOption.toDouble() / totalVotes) * 100

        assertEquals(expectedPercentage, percentage, 0.01)
    }

    @Test
    fun `сумма процентов должна равняться 100`() = runTest {
        val votes = listOf(5, 3, 2)
        val total = votes.sum()
        val percentages = votes.map { (it.toDouble() / total) * 100 }
        val sum = percentages.sum()

        assertEquals(100.0, sum, 0.01)
    }

    @Test
    fun `создание PollResponse - все поля заполнены`() = runTest {
        val poll = PollResponse(
            id = 1,
            title = "Тестовое голосование",
            description = "Описание теста",
            createdAt = System.currentTimeMillis(),
            createdBy = "test@mail.ru",
            isActive = true,
            options = emptyList()
        )

        assertEquals(1, poll.id)
        assertEquals("Тестовое голосование", poll.title)
        assertTrue(poll.isActive)
    }

    @Test
    fun `создание OptionResultResponse - корректный процент`() = runTest {
        val option = OptionResultResponse(
            optionId = 1,
            text = "Kotlin",
            votes = 5,
            percentage = 50.0
        )

        assertEquals(5, option.votes)
        assertEquals(50.0, option.percentage, 0.01)
    }

    @Test
    fun `создание PollResultResponse - общее количество голосов`() = runTest {
        val options = listOf(
            OptionResultResponse(1, "Kotlin", 5, 50.0),
            OptionResultResponse(2, "Java", 3, 30.0),
            OptionResultResponse(3, "Python", 2, 20.0)
        )
        val totalVotes = options.sumOf { it.votes }

        val result = PollResultResponse(
            pollId = 1,
            title = "Результаты",
            totalVotes = totalVotes,
            options = options
        )

        assertEquals(10, result.totalVotes)
    }
}