package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FolioDao {
    // Documents
    @Query("SELECT * FROM documents ORDER BY lastOpenedAt DESC")
    fun observeAllDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE isStarred = 1 ORDER BY lastOpenedAt DESC")
    fun observeStarredDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :docId LIMIT 1")
    suspend fun getDocumentById(docId: Long): DocumentEntity?

    @Query("SELECT * FROM documents WHERE id = :docId LIMIT 1")
    fun observeDocumentById(docId: Long): Flow<DocumentEntity?>

    @Query("SELECT * FROM documents WHERE filePath = :path LIMIT 1")
    suspend fun getDocumentByPath(path: String): DocumentEntity?

    @Query("SELECT COUNT(*) FROM documents")
    suspend fun getDocumentCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(doc: DocumentEntity): Long

    @Update
    suspend fun updateDocument(doc: DocumentEntity)

    @Query("DELETE FROM documents WHERE id = :docId")
    suspend fun deleteDocumentById(docId: Long)

    // Annotations
    @Query("SELECT * FROM annotations WHERE documentId = :docId ORDER BY createdAt ASC")
    fun observeAnnotationsForDocument(docId: Long): Flow<List<AnnotationEntity>>

    @Query("SELECT * FROM annotations WHERE documentId = :docId AND pageIndex = :pageIndex ORDER BY createdAt ASC")
    suspend fun getAnnotationsForPage(docId: Long, pageIndex: Int): List<AnnotationEntity>

    @Query("SELECT * FROM annotations WHERE documentId = :docId ORDER BY pageIndex ASC, createdAt ASC")
    suspend fun getAllAnnotationsForDocumentSync(docId: Long): List<AnnotationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnnotation(annotation: AnnotationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnnotations(annotations: List<AnnotationEntity>): List<Long>

    @Update
    suspend fun updateAnnotation(annotation: AnnotationEntity)

    @Update
    suspend fun updateAnnotations(annotations: List<AnnotationEntity>)

    @Query("DELETE FROM annotations WHERE id = :annotationId")
    suspend fun deleteAnnotationById(annotationId: Long)

    @Query("DELETE FROM annotations WHERE id IN (:ids)")
    suspend fun deleteAnnotationsByIds(ids: List<Long>)

    @androidx.room.Transaction
    suspend fun applyPartialEraseTransaction(
        removedIds: List<Long>,
        newFragments: List<AnnotationEntity>
    ): List<Long> {
        if (removedIds.isNotEmpty()) {
            deleteAnnotationsByIds(removedIds)
        }
        if (newFragments.isEmpty()) return emptyList()
        return insertAnnotations(newFragments.map { it.copy(id = 0L) })
    }

    @Query("DELETE FROM annotations WHERE documentId = :docId AND pageIndex = :pageIndex")
    suspend fun clearAnnotationsForPage(docId: Long, pageIndex: Int)

    @Query("DELETE FROM annotations WHERE documentId = :docId")
    suspend fun deleteAllAnnotationsForDocument(docId: Long)

    // Bookmarks
    @Query("SELECT * FROM bookmarks WHERE documentId = :docId ORDER BY pageIndex ASC")
    fun observeBookmarksForDocument(docId: Long): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Query("DELETE FROM bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmarkById(bookmarkId: Long)

    @Query("DELETE FROM bookmarks WHERE documentId = :docId AND pageIndex = :pageIndex")
    suspend fun deleteBookmarkForPage(docId: Long, pageIndex: Int)

    @Query("DELETE FROM bookmarks WHERE documentId = :docId")
    suspend fun deleteAllBookmarksForDocument(docId: Long)

    // History (retain 500+ recent records)
    @Query("SELECT * FROM reading_history ORDER BY timestamp DESC LIMIT 600")
    fun observeHistory(): Flow<List<HistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: HistoryEntity): Long

    @Query("DELETE FROM reading_history WHERE documentId = :docId")
    suspend fun deleteHistoryForDocument(docId: Long)

    @Query("DELETE FROM reading_history")
    suspend fun clearAllHistory()

    // Saved Handwritten Signatures
    @Query("SELECT * FROM saved_signatures ORDER BY createdAt DESC")
    fun observeSavedSignatures(): Flow<List<SavedSignatureEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedSignature(signature: SavedSignatureEntity): Long

    @Query("DELETE FROM saved_signatures WHERE id = :signatureId")
    suspend fun deleteSavedSignature(signatureId: Long)
}
