package com.moviclub.app.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Cache local das mensagens de chat 1-para-1 (`cached_chat_messages`).
 *
 * O índice `(chat_id, created_at)` acelera a exibição cronológica da conversa e a consulta da
 * prévia da última mensagem na lista de amigos.
 */
@Entity(
    tableName = "cached_chat_messages",
    indices = [Index(value = ["chat_id", "created_at"])]
)
data class CachedChatMessageEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "chat_id")
    val chatId: String,
    @ColumnInfo(name = "sender_uid")
    val senderUid: String,
    @ColumnInfo(name = "text")
    val text: String,
    @ColumnInfo(name = "reactions_json")
    val reactionsJson: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
