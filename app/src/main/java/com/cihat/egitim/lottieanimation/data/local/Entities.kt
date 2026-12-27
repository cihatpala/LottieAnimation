package com.cihat.egitim.lottieanimation.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * Rows are never removed when the user deletes something that may already be on the server:
 * they are marked [deleted] so the deletion reaches the user's other devices.
 * [dirty] marks a row that has changes the server has not seen yet.
 * [ownerId] is the account the row belongs to, or an empty string before the first sign-in.
 */

@Entity(tableName = "categories", indices = [Index("ownerId"), Index("parentId")])
data class CategoryEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val parentId: String?,
    val name: String,
    val position: Int,
    val updatedAt: Long,
    val deleted: Boolean,
    val dirty: Boolean
)

@Entity(tableName = "quizzes", indices = [Index("ownerId"), Index("categoryId")])
data class QuizEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val categoryId: String?,
    val name: String,
    val boxCount: Int,
    val position: Int,
    val sourcePostId: String?,
    val sourceAuthorId: String?,
    val sourceAuthorName: String?,
    val sourceAuthorPhotoUrl: String?,
    val updatedAt: Long,
    val deleted: Boolean,
    val dirty: Boolean
)

@Entity(
    tableName = "questions",
    foreignKeys = [
        ForeignKey(
            entity = QuizEntity::class,
            parentColumns = ["id"],
            childColumns = ["quizId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("quizId")]
)
data class QuestionEntity(
    @PrimaryKey val id: String,
    val quizId: String,
    val text: String,
    val answer: String,
    val options: List<String>,
    val correctOption: Int?,
    val explanation: String,
    val topic: String,
    val box: Int,
    val nextReviewAt: Long?,
    val position: Int,
    val updatedAt: Long,
    val deleted: Boolean,
    val dirty: Boolean
)

@Entity(tableName = "settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String
)
