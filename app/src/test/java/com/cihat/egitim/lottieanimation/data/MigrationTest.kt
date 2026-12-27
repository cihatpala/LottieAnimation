package com.cihat.egitim.lottieanimation.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.cihat.egitim.lottieanimation.data.local.AppDatabase
import com.cihat.egitim.lottieanimation.domain.model.CategoryTree
import com.cihat.egitim.lottieanimation.data.local.toDomain
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Opens a database made by the released version 2 and checks that nothing is lost. */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun createVersion2(name: String, fill: (SQLiteDatabase) -> Unit) {
        val file = context.getDatabasePath(name).apply { parentFile!!.mkdirs(); delete() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            listOf(
                "CREATE TABLE folders (id INTEGER NOT NULL, name TEXT NOT NULL, PRIMARY KEY(id))",
                "CREATE TABLE folder_headings (id INTEGER NOT NULL, name TEXT NOT NULL, folderId INTEGER NOT NULL, parentId INTEGER, PRIMARY KEY(id), FOREIGN KEY(folderId) REFERENCES folders(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(parentId) REFERENCES folder_headings(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
                "CREATE INDEX index_folder_headings_folderId ON folder_headings (folderId)",
                "CREATE INDEX index_folder_headings_parentId ON folder_headings (parentId)",
                "CREATE TABLE quizzes (id INTEGER NOT NULL, name TEXT NOT NULL, folderId INTEGER, boxCount INTEGER NOT NULL, author TEXT, authorName TEXT, authorPhotoUrl TEXT, isImported INTEGER NOT NULL, PRIMARY KEY(id), FOREIGN KEY(folderId) REFERENCES folders(id) ON UPDATE NO ACTION ON DELETE SET NULL)",
                "CREATE INDEX index_quizzes_folderId ON quizzes (folderId)",
                "CREATE TABLE questions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, quizId INTEGER NOT NULL, boxIndex INTEGER NOT NULL, text TEXT NOT NULL, answer TEXT NOT NULL, topic TEXT NOT NULL, subtopic TEXT NOT NULL, FOREIGN KEY(quizId) REFERENCES quizzes(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
                "CREATE INDEX index_questions_quizId ON questions (quizId)",
                "CREATE TABLE sub_headings (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, quizId INTEGER NOT NULL, name TEXT NOT NULL, boxIndex INTEGER NOT NULL, FOREIGN KEY(quizId) REFERENCES quizzes(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
                "CREATE INDEX index_sub_headings_quizId ON sub_headings (quizId)",
                "CREATE TABLE settings (`key` TEXT NOT NULL, value TEXT NOT NULL, PRIMARY KEY(`key`))",
                "CREATE TABLE user_session (uid TEXT NOT NULL, name TEXT, email TEXT, photoUrl TEXT, PRIMARY KEY(uid))",
                "PRAGMA user_version = 2"
            ).forEach(db::execSQL)
            fill(db)
        }
    }

    @Test
    fun `quizzes, boxes and headings of version 2 are kept`() = runBlocking {
        createVersion2("v2.db") { db ->
            db.execSQL("INSERT INTO folders VALUES (0, 'Tarih'), (1, 'Boş')")
            db.execSQL("INSERT INTO folder_headings VALUES (0, 'Osmanlı', 0, NULL), (1, 'Kuruluş', 0, 0)")
            db.execSQL("INSERT INTO quizzes VALUES (0, 'Savaşlar', 0, 4, NULL, 'Pala', 'photo', 0)")
            db.execSQL("INSERT INTO quizzes VALUES (1, 'Alınan', NULL, 2, 'user1', 'User 1', 'photo1', 1)")
            db.execSQL("INSERT INTO questions VALUES (1, 0, 0, 'S1', 'C1', '', ''), (2, 0, 3, 'S2', 'C2', 'Osmanlı', 'Kuruluş'), (3, 1, 1, 'S3', 'C3', 'Genel', '')")
            db.execSQL("INSERT INTO sub_headings VALUES (1, 1, 'Demo', 0)")
            db.execSQL("INSERT INTO settings VALUES ('theme', 'DARK')")
            db.execSQL("INSERT INTO user_session VALUES ('u', 'Pala', NULL, NULL)")
        }
        // Opening also makes Room compare every table with the entities.
        val db = AppDatabase.create(context, "v2.db")
        val dao = db.libraryDao()

        val categories = dao.categories("").map { it.toDomain() }
        val kurulus = categories.single { it.name == "Kuruluş" }
        assertEquals(listOf("Tarih", "Osmanlı", "Kuruluş"), CategoryTree.path(categories, kurulus.id))
        assertEquals(4, categories.size)

        val quizzes = dao.quizzes("")
        assertEquals(listOf("Savaşlar", "Alınan"), quizzes.map { it.name })
        val own = quizzes[0]
        assertEquals(categories.single { it.name == "Tarih" }.id, own.categoryId)
        assertNull(own.sourceAuthorName)
        assertEquals("User 1", quizzes[1].sourceAuthorName)
        assertTrue(quizzes.all { it.dirty })

        val questions = dao.allQuestions(own.id)
        assertEquals(listOf("S1" to 0, "S2" to 3), questions.map { it.text to it.box })
        assertEquals("Osmanlı > Kuruluş", questions[1].topic)
        assertEquals("DARK", db.settingsDao().get("theme"))
        db.close()
    }

    @Test
    fun `an empty version 2 database opens`() = runBlocking {
        createVersion2("empty.db") {}
        val db = AppDatabase.create(context, "empty.db")
        assertTrue(db.libraryDao().quizzes("").isEmpty())
        db.close()
    }
}
