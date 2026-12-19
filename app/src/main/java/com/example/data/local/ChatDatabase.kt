package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.model.AiProvider
import com.example.domain.model.ChatMessage
import com.example.domain.model.FailoverAttempt
import com.example.domain.model.KeyStatus
import com.example.domain.model.MessageRole
import com.example.domain.model.MoneyMakerGeneratorType
import com.example.domain.model.SavedMoneyMakerOutput
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String,
    val content: String,
    val providerId: String? = null,
    val modelUsed: String? = null,
    val tokensUsed: Int = 0,
    val latencyMs: Long? = null,
    val failoverTraceJson: String? = null,
    val troubleshootingHint: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "saved_outputs")
data class SavedOutputEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val generatorType: String,
    val title: String,
    val content: String,
    val providerId: String? = null,
    val modelUsed: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages ORDER BY createdAt ASC, id ASC")
    fun observeAllMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("SELECT COUNT(*) FROM chat_messages WHERE role = 'ASSISTANT'")
    suspend fun getAssistantMessageCount(): Int

    @Query("SELECT COALESCE(SUM(tokensUsed), 0) FROM chat_messages")
    suspend fun getTotalTokensUsed(): Int

    @Query("SELECT * FROM chat_messages WHERE role = 'ASSISTANT' ORDER BY createdAt DESC, id DESC LIMIT 1")
    suspend fun getLastAssistantMessage(): ChatMessageEntity?

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteMessageById(id: Long)

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}

@Dao
interface SavedOutputDao {
    @Query("SELECT * FROM saved_outputs ORDER BY createdAt DESC, id DESC")
    fun observeAllSavedOutputs(): Flow<List<SavedOutputEntity>>

    @Query("SELECT * FROM saved_outputs")
    suspend fun getAllSavedOutputsSync(): List<SavedOutputEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedOutput(entity: SavedOutputEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<SavedOutputEntity>)

    @Query("DELETE FROM saved_outputs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saved_outputs")
    suspend fun clearAll()
}

@Database(
    entities = [ChatMessageEntity::class, SavedOutputEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class OmniRouterDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun savedOutputDao(): SavedOutputDao

    companion object {
        @Volatile
        private var INSTANCE: OmniRouterDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_outputs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `generatorType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `providerId` TEXT,
                        `modelUsed` TEXT,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        fun getInstance(context: Context): OmniRouterDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OmniRouterDatabase::class.java,
                    "omnirouter_offline.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

class ChatRepository(private val chatDao: ChatDao) {

    val messagesFlow: Flow<List<ChatMessage>> = chatDao.observeAllMessages().map { rows ->
        rows.map { it.toDomain() }
    }

    suspend fun saveMessage(message: ChatMessage): Long {
        return chatDao.insertMessage(message.toEntity())
    }

    suspend fun deleteMessage(id: Long) {
        chatDao.deleteMessageById(id)
    }

    suspend fun clearHistory() {
        chatDao.clearAll()
    }

    suspend fun getHistoricalSessionMetrics(): Pair<Int, Int> {
        val count = chatDao.getAssistantMessageCount()
        val tokens = chatDao.getTotalTokensUsed()
        return count to tokens
    }

    suspend fun getLastAssistantMessage(): ChatMessage? {
        return chatDao.getLastAssistantMessage()?.toDomain()
    }

    private fun ChatMessageEntity.toDomain(): ChatMessage {
        val parsedAttempts = parseFailoverJson(failoverTraceJson)
        return ChatMessage(
            id = id,
            role = runCatching { MessageRole.valueOf(role) }.getOrDefault(MessageRole.ASSISTANT),
            content = content,
            provider = AiProvider.fromId(providerId),
            modelUsed = modelUsed,
            tokensUsed = tokensUsed,
            latencyMs = latencyMs,
            failoverAttempts = parsedAttempts,
            troubleshootingHint = troubleshootingHint,
            createdAt = createdAt,
        )
    }

    private fun ChatMessage.toEntity(): ChatMessageEntity {
        return ChatMessageEntity(
            id = id,
            role = role.name,
            content = content,
            providerId = provider?.id,
            modelUsed = modelUsed,
            tokensUsed = tokensUsed,
            latencyMs = latencyMs,
            failoverTraceJson = serializeFailoverJson(failoverAttempts),
            troubleshootingHint = troubleshootingHint,
            createdAt = createdAt,
        )
    }

    private fun serializeFailoverJson(attempts: List<FailoverAttempt>): String? {
        if (attempts.isEmpty()) return null
        val arr = JSONArray()
        attempts.forEach { attempt ->
            arr.put(
                JSONObject().apply {
                    put("providerId", attempt.provider.id)
                    put("model", attempt.model)
                    put("status", attempt.status.name)
                    put("httpCode", attempt.httpCode ?: JSONObject.NULL)
                    put("latencyMs", attempt.latencyMs)
                    put("detail", attempt.detail)
                },
            )
        }
        return arr.toString()
    }

    private fun parseFailoverJson(raw: String?): List<FailoverAttempt> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val provider = AiProvider.fromId(obj.optString("providerId")) ?: continue
                    val status = runCatching { KeyStatus.valueOf(obj.optString("status")) }
                        .getOrDefault(KeyStatus.NETWORK_ERROR)
                    val httpCode = if (obj.isNull("httpCode")) null else obj.optInt("httpCode")
                    add(
                        FailoverAttempt(
                            provider = provider,
                            model = obj.optString("model", provider.defaultModel),
                            status = status,
                            httpCode = httpCode,
                            latencyMs = obj.optLong("latencyMs", 0L),
                            detail = obj.optString("detail", ""),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

class SavedOutputRepository(private val dao: SavedOutputDao) {

    val savedOutputsFlow: Flow<List<SavedMoneyMakerOutput>> =
        dao.observeAllSavedOutputs().map { rows ->
            rows.map { row ->
                SavedMoneyMakerOutput(
                    id = row.id,
                    generatorType = MoneyMakerGeneratorType.entries.firstOrNull {
                        it.id == row.generatorType
                    } ?: MoneyMakerGeneratorType.PROPOSAL,
                    title = row.title,
                    content = row.content,
                    provider = AiProvider.fromId(row.providerId),
                    modelUsed = row.modelUsed,
                    createdAt = row.createdAt,
                )
            }
        }

    suspend fun saveOutput(output: SavedMoneyMakerOutput): Long {
        return dao.insertSavedOutput(
            SavedOutputEntity(
                id = output.id,
                generatorType = output.generatorType.id,
                title = output.title,
                content = output.content,
                providerId = output.provider?.id,
                modelUsed = output.modelUsed,
                createdAt = output.createdAt,
            ),
        )
    }

    /**
     * Imports backup outputs with deduplication: avoids re-inserting identical
     * type, title, and content pairs so backup restoration is idempotent.
     */
    suspend fun importOutputs(outputs: List<SavedMoneyMakerOutput>) {
        if (outputs.isEmpty()) return
        val existing = dao.getAllSavedOutputsSync()
        val existingSignatures = existing.map { "${it.generatorType}::${it.title}::${it.content}" }.toSet()

        val newEntities = outputs.filter { out ->
            "${out.generatorType.id}::${out.title}::${out.content}" !in existingSignatures
        }.map { output ->
            SavedOutputEntity(
                generatorType = output.generatorType.id,
                title = output.title,
                content = output.content,
                providerId = output.provider?.id,
                modelUsed = output.modelUsed,
                createdAt = output.createdAt,
            )
        }

        if (newEntities.isNotEmpty()) {
            dao.insertAll(newEntities)
        }
    }

    suspend fun deleteOutput(id: Long) {
        dao.deleteById(id)
    }
}
