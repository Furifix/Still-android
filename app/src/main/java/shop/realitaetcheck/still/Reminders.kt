package shop.realitaetcheck.still

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit

internal const val REFLECT="shop.realitaetcheck.still.REFLECT"
internal const val DREAM="shop.realitaetcheck.still.DREAM"
/** The place of the morning question for dreams among the times of day. */
internal const val DREAM_SLOT=3
/** A worker starts without the app, so it asks for the language itself. */
private suspend fun speak(context: Context) = Tongue.use(context,context.settingsStore.data.first()[Preference.language].orEmpty())
/** One line a day, never a reproach. */
internal fun called(time: LocalTime,day: LocalDate): String {
    val lines=when(time.hour) { in 4..10 -> listOf("Was bringt der Tag?","Ein Satz, bevor es losgeht?","Guten Morgen. Wie bist du aufgewacht?")
        in 11..16 -> listOf("Kurz Luft holen?","Was war bis jetzt gut?","Ein Gedanke zwischendurch?")
        else -> listOf("Was bleibt von heute?","Zwei Minuten nur für dich?","Magst du den Tag kurz ablegen?") }
    return tr(lines[Math.floorMod(day.toEpochDay().toInt(),lines.size)])
}

internal data class Reminder(val name: String,val time: String,val enabled: Boolean = false)
internal data class ReminderPlan(
    val slots: List<Reminder> = listOf(Reminder("Morgens","08:00"),Reminder("Abends","20:30"),Reminder("Eigene Zeit","12:00"),Reminder("Nach dem Aufwachen","07:00")),
    val days: Int = 127,
    val skip: Boolean = true
) {
    fun encode() = JSONObject().put("days",days).put("skip",skip).put("slots",JSONArray().apply {
        slots.forEach { put(JSONObject().put("time",it.time).put("enabled",it.enabled)) }
    }).toString()
    companion object {
        fun read(raw: String?): ReminderPlan {
            if(raw==null) return ReminderPlan()
            return runCatching {
                val data = JSONObject(raw)
                val slots = data.getJSONArray("slots")
                ReminderPlan(ReminderPlan().slots.mapIndexed { i,old ->
                    // Plans from before 2.2 know three times. The fourth then starts as it is.
                    val slot = slots.optJSONObject(i) ?: return@mapIndexed old
                    old.copy(time=LocalTime.parse(slot.getString("time")).toString(),enabled=slot.getBoolean("enabled"))
                },data.getInt("days"),data.getBoolean("skip"))
            }.getOrDefault(ReminderPlan())
        }
    }
}

internal fun scheduleReminders(context: Context, plan: ReminderPlan) {
    val work = WorkManager.getInstance(context)
    if(plan.days != 0 && plan.slots.any(Reminder::enabled)) {
        work.enqueueUniquePeriodicWork("still_reminders",ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ReminderWorker>(15,TimeUnit.MINUTES).build())
    } else work.cancelUniqueWork("still_reminders")
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context,params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx,Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) return Result.success()
        val manager = ctx.getSystemService(NotificationManager::class.java)
        if(!manager.areNotificationsEnabled()) return Result.success()
        val plan = ReminderPlan.read(ctx.settingsStore.data.first()[Preference.reminders])
        val day = LocalDate.now()
        if(plan.days and (1 shl (day.dayOfWeek.value-1)) == 0) return Result.success()
        val now = LocalTime.now().toSecondOfDay()
        val history = ctx.getSharedPreferences("reminder_history",Context.MODE_PRIVATE)
        val due = plan.slots.withIndex().filter { (index,slot) ->
            val start = LocalTime.parse(slot.time).toSecondOfDay()
            slot.enabled && now in start until start+7200 && history.getString("slot_$index","") != day.toString()
        }
        if(due.isEmpty()) return Result.success()
        val dream=due.any { it.index==DREAM_SLOT }
        if(plan.skip) {
            val vault=Vault()
            val found=runCatching { ctx.journal.entries().all().any { row ->
                val note=Note.read(JSONObject(vault.open(row.payload,"entry:${row.id}").decodeToString()))
                note.day==day.toString() && note.completed && note.dream==dream
            } }.getOrDefault(true)
            if(found) return Result.success()
        }
        speak(ctx)
        val channel = "still_local"
        manager.createNotificationChannel(NotificationChannel(channel,tr("Erinnerungen"),NotificationManager.IMPORTANCE_DEFAULT))
        val intent=Intent(ctx,MainActivity::class.java).setAction(if(dream) DREAM else REFLECT)
        val pending=PendingIntent.getActivity(ctx,if(dream) 2 else 1,intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        manager.notify(1,NotificationCompat.Builder(ctx,channel).setSmallIcon(R.drawable.still_notification)
            .setContentTitle("Still").setContentText(if(dream) tr("Hast du geträumt?") else called(LocalTime.now(),day))
            .setVisibility(NotificationCompat.VISIBILITY_SECRET).setAutoCancel(true).setContentIntent(pending).build())
        history.edit().apply { due.forEach { (i,_) -> putString("slot_$i",day.toString()) } }.apply()
        return Result.success()
    }
}
