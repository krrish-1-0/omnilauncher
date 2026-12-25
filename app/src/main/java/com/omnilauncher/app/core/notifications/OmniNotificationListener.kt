package com.omnilauncher.app.core.notifications

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class LiveMediaState(
    val title: String,
    val artist: String,
    val isPlaying: Boolean
)

class OmniNotificationListener : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            emitMediaState(activeController)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            emitMediaState(activeController)
        }

        override fun onSessionDestroyed() {
            detachActiveController()
            refreshActiveMediaSession()
        }
    }

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            updateActiveController(controllers.orEmpty())
        }

    override fun onListenerConnected() {
        super.onListenerConnected()
        recomputeCounts()
        attachMediaSessionListener()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        detachMediaSessionListener()
        _unreadCounts.value = emptyMap()
        _nowPlaying.value = null
    }

    override fun onDestroy() {
        detachMediaSessionListener()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        recomputeCounts()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        recomputeCounts()
    }

    private fun recomputeCounts() {
        val active = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
        val counts = active
            .filter { sbn ->
                !sbn.isOngoing && (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0
            }
            .groupingBy { it.packageName }
            .eachCount()
        _unreadCounts.value = counts
    }

    private fun attachMediaSessionListener() {
        detachMediaSessionListener()
        val manager = runCatching {
            getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        }.getOrNull() ?: return
        val component = ComponentName(this, OmniNotificationListener::class.java)
        mediaSessionManager = manager
        runCatching {
            manager.addOnActiveSessionsChangedListener(sessionsChangedListener, component, mainHandler)
            updateActiveController(manager.getActiveSessions(component).orEmpty())
        }
    }

    private fun detachMediaSessionListener() {
        runCatching {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        }
        mediaSessionManager = null
        detachActiveController()
    }

    private fun refreshActiveMediaSession() {
        val manager = mediaSessionManager ?: return
        val component = ComponentName(this, OmniNotificationListener::class.java)
        val sessions = runCatching { manager.getActiveSessions(component).orEmpty() }
            .getOrDefault(emptyList())
        updateActiveController(sessions)
    }

    private fun updateActiveController(controllers: List<MediaController>) {
        val preferred = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull()

        if (activeController?.sessionToken != preferred?.sessionToken) {
            detachActiveController()
            activeController = preferred
            preferred?.let {
                runCatching { it.registerCallback(controllerCallback, mainHandler) }
            }
        }
        emitMediaState(preferred)
    }

    private fun detachActiveController() {
        activeController?.let {
            runCatching { it.unregisterCallback(controllerCallback) }
        }
        activeController = null
    }

    private fun emitMediaState(controller: MediaController?) {
        if (controller == null) {
            _nowPlaying.value = null
            return
        }
        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                ?.takeIf { it.isNotBlank() }
        if (title == null) {
            _nowPlaying.value = null
            return
        }
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                .orEmpty()
        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
        _nowPlaying.value = LiveMediaState(
            title = title,
            artist = artist,
            isPlaying = isPlaying
        )
    }

    companion object {
        private val _unreadCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
        val unreadCounts: StateFlow<Map<String, Int>> = _unreadCounts.asStateFlow()

        private val _nowPlaying = MutableStateFlow<LiveMediaState?>(null)
        val nowPlaying: StateFlow<LiveMediaState?> = _nowPlaying.asStateFlow()

        fun isNotificationListenerEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val target = ComponentName(context, OmniNotificationListener::class.java)
            return flat.split(':').any { entry ->
                ComponentName.unflattenFromString(entry) == target
            }
        }
    }
}
