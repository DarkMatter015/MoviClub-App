package com.moviclub.app.core.sync

import android.content.Intent

/**
 * Destinos tipados de deep-link para notificações sociais, serializados como extras de [Intent]
 * entre [LocalNotificationHelper] e `MainActivity`.
 */
sealed interface SocialNotificationNavTarget {
    data class Chat(
        val friendUid: String,
        val friendName: String,
        val friendUsername: String
    ) : SocialNotificationNavTarget

    data object Feed : SocialNotificationNavTarget

    data object Friends : SocialNotificationNavTarget

    companion object {
        const val EXTRA_TARGET_TYPE = "extra_social_nav_target_type"
        const val EXTRA_FRIEND_UID = "extra_social_nav_friend_uid"
        const val EXTRA_FRIEND_NAME = "extra_social_nav_friend_name"
        const val EXTRA_FRIEND_USERNAME = "extra_social_nav_friend_username"

        const val TYPE_CHAT = "chat"
        const val TYPE_FEED = "feed"
        const val TYPE_FRIENDS = "friends"

        fun fromIntent(intent: Intent?): SocialNotificationNavTarget? {
            val type = intent?.getStringExtra(EXTRA_TARGET_TYPE) ?: return null
            return when (type) {
                TYPE_CHAT -> {
                    val friendUid = intent.getStringExtra(EXTRA_FRIEND_UID)
                        ?.takeIf { it.isNotBlank() }
                        ?: return null
                    Chat(
                        friendUid = friendUid,
                        friendName = intent.getStringExtra(EXTRA_FRIEND_NAME).orEmpty(),
                        friendUsername = intent.getStringExtra(EXTRA_FRIEND_USERNAME).orEmpty()
                    )
                }

                TYPE_FEED -> Feed
                TYPE_FRIENDS -> Friends
                else -> null
            }
        }

        fun writeToIntent(intent: Intent, target: SocialNotificationNavTarget) {
            when (target) {
                is Chat -> {
                    intent.putExtra(EXTRA_TARGET_TYPE, TYPE_CHAT)
                    intent.putExtra(EXTRA_FRIEND_UID, target.friendUid)
                    intent.putExtra(EXTRA_FRIEND_NAME, target.friendName)
                    intent.putExtra(EXTRA_FRIEND_USERNAME, target.friendUsername)
                }

                Feed -> intent.putExtra(EXTRA_TARGET_TYPE, TYPE_FEED)
                Friends -> intent.putExtra(EXTRA_TARGET_TYPE, TYPE_FRIENDS)
            }
        }
    }
}
