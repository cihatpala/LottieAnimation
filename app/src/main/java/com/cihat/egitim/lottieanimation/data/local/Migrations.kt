package com.cihat.egitim.lottieanimation.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Version 2 kept folders and headings in two tables with numeric ids that were only unique
 * on one phone. Version 3 has a single category tree and globally unique ids, which sync
 * between devices needs. All quizzes, questions and box positions are carried over.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val now = System.currentTimeMillis()

        db.execSQL("ALTER TABLE quizzes RENAME TO old_quizzes")
        db.execSQL("ALTER TABLE questions RENAME TO old_questions")
        // Index names are global in SQLite, so the old one must go before the new one is made.
        db.execSQL("DROP INDEX IF EXISTS index_questions_quizId")

        db.execSQL("CREATE TABLE IF NOT EXISTS categories (id TEXT NOT NULL, ownerId TEXT NOT NULL, parentId TEXT, name TEXT NOT NULL, position INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deleted INTEGER NOT NULL, dirty INTEGER NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_categories_ownerId ON categories (ownerId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_categories_parentId ON categories (parentId)")
        db.execSQL("CREATE TABLE IF NOT EXISTS quizzes (id TEXT NOT NULL, ownerId TEXT NOT NULL, categoryId TEXT, name TEXT NOT NULL, boxCount INTEGER NOT NULL, position INTEGER NOT NULL, sourcePostId TEXT, sourceAuthorId TEXT, sourceAuthorName TEXT, sourceAuthorPhotoUrl TEXT, updatedAt INTEGER NOT NULL, deleted INTEGER NOT NULL, dirty INTEGER NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_quizzes_ownerId ON quizzes (ownerId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_quizzes_categoryId ON quizzes (categoryId)")
        db.execSQL("CREATE TABLE IF NOT EXISTS questions (id TEXT NOT NULL, quizId TEXT NOT NULL, text TEXT NOT NULL, answer TEXT NOT NULL, options TEXT NOT NULL, correctOption INTEGER, explanation TEXT NOT NULL, topic TEXT NOT NULL, box INTEGER NOT NULL, nextReviewAt INTEGER, position INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deleted INTEGER NOT NULL, dirty INTEGER NOT NULL, PRIMARY KEY(id), FOREIGN KEY(quizId) REFERENCES quizzes(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_questions_quizId ON questions (quizId)")

        val newId = "lower(hex(randomblob(16)))"
        db.execSQL("CREATE TABLE map_folder (oldId INTEGER PRIMARY KEY NOT NULL, newId TEXT NOT NULL)")
        db.execSQL("CREATE TABLE map_heading (oldId INTEGER PRIMARY KEY NOT NULL, newId TEXT NOT NULL)")
        db.execSQL("CREATE TABLE map_quiz (oldId INTEGER PRIMARY KEY NOT NULL, newId TEXT NOT NULL)")
        db.execSQL("INSERT INTO map_folder SELECT id, $newId FROM folders")
        db.execSQL("INSERT INTO map_heading SELECT id, $newId FROM folder_headings")
        db.execSQL("INSERT INTO map_quiz SELECT id, $newId FROM old_quizzes")

        db.execSQL(
            """
            INSERT INTO categories (id, ownerId, parentId, name, position, updatedAt, deleted, dirty)
            SELECT m.newId, '', NULL, f.name, f.id, $now, 0, 1
            FROM folders f JOIN map_folder m ON m.oldId = f.id
            """
        )
        db.execSQL(
            """
            INSERT INTO categories (id, ownerId, parentId, name, position, updatedAt, deleted, dirty)
            SELECT m.newId, '', COALESCE(p.newId, f.newId), h.name, h.id, $now, 0, 1
            FROM folder_headings h
            JOIN map_heading m ON m.oldId = h.id
            JOIN map_folder f ON f.oldId = h.folderId
            LEFT JOIN map_heading p ON p.oldId = h.parentId
            """
        )
        db.execSQL(
            """
            INSERT INTO quizzes (id, ownerId, categoryId, name, boxCount, position, sourcePostId,
                sourceAuthorId, sourceAuthorName, sourceAuthorPhotoUrl, updatedAt, deleted, dirty)
            SELECT m.newId, '', f.newId, q.name,
                MAX(q.boxCount, 1, COALESCE((SELECT MAX(x.boxIndex) + 1 FROM old_questions x WHERE x.quizId = q.id), 1)),
                q.id, NULL, NULL,
                CASE WHEN q.author IS NULL THEN NULL ELSE COALESCE(q.authorName, q.author) END,
                CASE WHEN q.author IS NULL THEN NULL ELSE q.authorPhotoUrl END,
                $now, 0, 1
            FROM old_quizzes q
            JOIN map_quiz m ON m.oldId = q.id
            LEFT JOIN map_folder f ON f.oldId = q.folderId
            """
        )
        db.execSQL(
            """
            INSERT INTO questions (id, quizId, text, answer, options, correctOption, explanation,
                topic, box, nextReviewAt, position, updatedAt, deleted, dirty)
            SELECT $newId, m.newId, q.text, q.answer, '[]', NULL, '',
                CASE WHEN q.subtopic = '' THEN q.topic
                     WHEN q.topic = '' THEN q.subtopic
                     ELSE q.topic || ' > ' || q.subtopic END,
                q.boxIndex, NULL, q.id, $now, 0, 1
            FROM old_questions q JOIN map_quiz m ON m.oldId = q.quizId
            """
        )

        listOf(
            "map_folder", "map_heading", "map_quiz",
            "old_questions", "sub_headings", "old_quizzes", "folder_headings", "folders",
            // Firebase already keeps the session, so the copy is not needed.
            "user_session"
        ).forEach { db.execSQL("DROP TABLE IF EXISTS $it") }
    }
}
