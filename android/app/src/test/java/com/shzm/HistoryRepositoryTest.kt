package com.shzm

import com.shzm.data.local.RecognitionHistoryDao
import com.shzm.data.local.RecognitionHistoryEntity
import com.shzm.data.repository.HistoryRepositoryImpl
import com.shzm.domain.model.HistoryItem
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class HistoryRepositoryTest {

    private val dao = mockk<RecognitionHistoryDao>()
    private val repository = HistoryRepositoryImpl(dao)

    @Test
    fun testEntityDomainMapping() {
        val item = HistoryItem(
            id = 42,
            songId = "uuid-101",
            title = "Starboy",
            artistNames = "The Weeknd, Daft Punk",
            albumTitle = "Starboy",
            artworkUrl = "https://example.com/art.jpg",
            confidence = 0.95f,
            recognizedAt = 1700000000000L
        )

        val entity = RecognitionHistoryEntity.fromDomain(item)
        assertEquals(42L, entity.id)
        assertEquals("uuid-101", entity.songId)
        assertEquals("Starboy", entity.title)
        assertEquals("The Weeknd, Daft Punk", entity.artistNames)
        assertEquals(0.95f, entity.confidence)

        val mappedBack = entity.toDomain()
        assertEquals(item, mappedBack)
    }

    @Test
    fun testGetHistoryStream() = runBlocking {
        val entities = listOf(
            RecognitionHistoryEntity(
                id = 1,
                songId = "uuid-10",
                title = "Song A",
                artistNames = "Artist A",
                albumTitle = null,
                artworkUrl = null,
                confidence = 0.88f,
                recognizedAt = 1000L
            )
        )
        every { dao.getAllHistory() } returns flowOf(entities)

        val result = repository.getHistory().first()
        assertEquals(1, result.size)
        assertEquals("Song A", result[0].title)
        assertEquals(0.88f, result[0].confidence)
    }

    @Test
    fun testSaveHistoryDelegatesToDao() = runBlocking {
        val item = HistoryItem(
            id = 0,
            songId = "uuid-20",
            title = "Song B",
            artistNames = "Artist B",
            confidence = 0.92f
        )
        coEvery { dao.insert(any()) } returns 5L

        val id = repository.saveHistory(item)
        assertEquals(5L, id)
        coVerify { dao.insert(match { it.title == "Song B" && it.songId == "uuid-20" }) }
    }
}
