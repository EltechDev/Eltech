package com.rozetka.epolitech.weights

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.graphics.drawable.IconCompat
import androidx.work.*
import coil.imageLoader
import coil.request.ImageRequest
import com.rozetka.data.SecureStorage
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CancellationException
import java.security.MessageDigest
import com.rozetka.epolitech.MainActivity
import com.rozetka.epolitech.R
import com.rozetka.network.MospolytechMethods
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class MessagePollingWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams), KoinComponent {

    private val repository: MospolytechMethods by inject()
    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        const val WORK_NAME = "MessagePollingWorker"
        const val ALERT_CHANNEL_ID = "msg_alerts_high_v4"
        const val REPLY_ACTION_KEY = "key_text_reply"
        const val ACTION_REPLY = "com.rozetka.epolitech.ACTION_REPLY"

        fun schedule(context: Context) {
            val manager = WorkManager.getInstance(context)
            manager.cancelUniqueWork(WORK_NAME)
            if (!SecureStorage(context).getChatNotificationState()) {
                manager.cancelUniqueWork("message_polling_v2")
                return
            }
            val request = PeriodicWorkRequestBuilder<MessagePollingWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            manager.enqueueUniquePeriodicWork("message_polling_v2", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val storage = SecureStorage(context)
        if (!storage.getChatNotificationState() || !NotificationManagerCompat.from(context).areNotificationsEnabled()) return@withContext Result.success()
        val token = storage.getToken()?.takeIf { it.isNotBlank() } ?: return@withContext Result.success()
        try {
            createNotificationChannels()
            if (Build.VERSION.SDK_INT >= 26 && notificationManager.getNotificationChannel(ALERT_CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE) return@withContext Result.success()
            val messages = repository.getMsgDialogues(token)
            fun digest(value: String) = MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
            val account = digest(token)
            val prefs = context.getSharedPreferences("message_notifications_v2", Context.MODE_PRIVATE)
            for (dialog in messages) {
                if (isStopped || storage.getToken() != token || !storage.getChatNotificationState()) break
                val message = dialog.lastmessage
                val key = account + ":" + dialog.id
                val fingerprint = digest(message.datetime + message.from + message.text + message.files.toString())
                if (prefs.getString(key, null) == fingerprint) continue
                if (message.from != "you" && !message.readed) {
                    val name = dialog.opponent.name ?: "Пользователь"
                    val avatar = fetchAvatar(dialog.opponent.avatar, name)
                    if (storage.getToken() != token || !storage.getChatNotificationState()) break
                    showNewMessageNotification(name, message.text.ifBlank { "Вложение" }, avatar, key.hashCode(), dialog.id)
                }
                prefs.edit().putString(key, fingerprint).apply()
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("MessageWorker", "Polling failed", e)
            Result.retry()
        }
    }

    private suspend fun fetchAvatar(url: String?, name: String): Bitmap {
        if (!url.isNullOrBlank()) {
            try {
                val request = ImageRequest.Builder(context).data(url).allowHardware(false).build()
                val result = context.imageLoader.execute(request)
                (result.drawable as? BitmapDrawable)?.bitmap?.let { return it }
            } catch (e: Exception) { /* ignore */ }
        }
        return createAvatarPlaceholder(name)
    }

    private fun createAvatarPlaceholder(name: String): Bitmap {
        val size = 150
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val colors = listOf("#EF5350", "#66BB6A", "#42A5F5", "#FFCA28", "#AB47BC", "#26A69A")
        paint.color = Color.parseColor(colors[(name.hashCode() and Int.MAX_VALUE) % colors.size])
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        paint.color = Color.WHITE
        paint.textSize = 70f
        paint.isFakeBoldText = true
        paint.textAlign = Paint.Align.CENTER
        val initial = name.trim().firstOrNull()?.uppercase() ?: "?"
        val textBaseline = (canvas.height / 2f) - ((paint.descent() + paint.ascent()) / 2f)
        canvas.drawText(initial, size / 2f, textBaseline, paint)
        return bitmap
    }

    private fun showNewMessageNotification(title: String, text: String, avatarBitmap: Bitmap, msgId: Int, dialogId: String) {
        val intent = Intent(context, MainActivity::class.java)
        val mainPI = PendingIntent.getActivity(context, msgId, intent, PendingIntent.FLAG_IMMUTABLE)

        val sender = Person.Builder()
            .setName(title)
            .setIcon(IconCompat.createWithBitmap(avatarBitmap))
            .build()

        val messagingStyle = NotificationCompat.MessagingStyle(Person.Builder().setName("Вы").build())
            .setConversationTitle(title)
            .addMessage(text, System.currentTimeMillis(), sender)

        val remoteInput = RemoteInput.Builder(REPLY_ACTION_KEY).setLabel("Ответить...").build()

        val replyIntent = Intent(context, MessageReplyReceiver::class.java).apply {
            action = ACTION_REPLY
            putExtra("dialog_id", dialogId)
            putExtra("notif_id", msgId)
            putExtra("account_key", notificationAccountKey(SecureStorage(context).getToken().orEmpty()))
        }

        val replyPI = PendingIntent.getBroadcast(
            context, msgId, replyIntent, PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val replyAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_send, "Ответить", replyPI
        ).addRemoteInput(remoteInput).build()

        val builder = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.square_academic_cap_2)
            .setStyle(messagingStyle)
            .setContentIntent(mainPI)
            .addAction(replyAction)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        notificationManager.notify(msgId, builder.build())
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(ALERT_CHANNEL_ID, "Сообщения", NotificationManager.IMPORTANCE_HIGH)
            notificationManager.createNotificationChannel(channel)
        }
    }
}