package app.insistente.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TaskDaoTest {
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).build()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun insert_with_only_title_roundtrips() = runBlocking {
        val id = db.taskDao().insert(TaskEntity(title = "x", createdAt = 1))
        val back = db.taskDao().byId(id)!!
        assertEquals("x", back.title)
        assertEquals(TaskStatus.PENDING, back.status)
        assertFalse(back.important)
    }
}
