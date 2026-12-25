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
import java.time.ZoneId
import java.util.concurrent.TimeUnit

internal const val REFLECT="shop.realitaetcheck.still.REFLECT"
internal const val LETTERS="shop.realitaetcheck.still.LETTERS"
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
    val slots: List<Reminder> = listOf(Reminder("Morgens","08:00"),Reminder("Abends","20:30"),Reminder("Eigene Zeit","12:00")),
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
                    val slot = slots.getJSONObject(i)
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
        if(plan.skip) {
            val vault=Vault()
            val found=runCatching { ctx.journal.entries().all().any { row ->
                val note=Note.read(JSONObject(vault.open(row.payload,"entry:${row.id}").decodeToString()))
                note.day==day.toString() && note.completed
            } }.getOrDefault(true)
            if(found) return Result.success()
        }
        speak(ctx)
        val channel = "still_local"
        manager.createNotificationChannel(NotificationChannel(channel,tr("Erinnerungen"),NotificationManager.IMPORTANCE_DEFAULT))
        val intent=Intent(ctx,MainActivity::class.java).setAction(REFLECT)
        val pending=PendingIntent.getActivity(ctx,1,intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        manager.notify(1,NotificationCompat.Builder(ctx,channel).setSmallIcon(R.drawable.still_notification)
            .setContentTitle("Still").setContentText(called(LocalTime.now(),day))
            .setVisibility(NotificationCompat.VISIBILITY_SECRET).setAutoCancel(true).setContentIntent(pending).build())
        history.edit().apply { due.forEach { (i,_) -> putString("slot_$i",day.toString()) } }.apply()
        return Result.success()
    }
}

/** One quiet piece of work per letter that is still closed. Anything that no longer waits is taken back. */
internal fun scheduleLetters(context: Context,letters: List<Note>) {
    val work=WorkManager.getInstance(context)
    val seen=context.getSharedPreferences("letter_plan",Context.MODE_PRIVATE)
    val wanted=letters.filter { it.sealed(LocalDate.now()) }.associate { it.id to it.opens }
    val before=seen.all.mapValues { it.value.toString() }
    if(before==wanted) return
    (before.keys-wanted.keys).forEach { id -> if(letters.none { it.id==id && it.opens.isNotBlank() && !it.opened }) work.cancelUniqueWork("letter_$id") }
    wanted.forEach { (id,opens) -> if(before[id]!=opens) {
        // Nine in the morning of its day. The notice names neither the letter nor a word of it.
        val at=LocalDate.parse(opens).atTime(9,0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        work.enqueueUniqueWork("letter_$id",ExistingWorkPolicy.REPLACE,OneTimeWorkRequestBuilder<LetterWorker>()
            .setInitialDelay((at-System.currentTimeMillis()).coerceAtLeast(0),TimeUnit.MILLISECONDS).build())
    } }
    seen.edit().clear().apply { wanted.forEach { (id,opens) -> putString(id,opens) } }.apply()
}
class LetterWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context,params) {
    override suspend fun doWork(): Result {
        val ctx=applicationContext
        if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(ctx,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) return Result.success()
        speak(ctx)
        val manager=ctx.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("still_letters",tr("Briefe an dich"),NotificationManager.IMPORTANCE_DEFAULT))
        val pending=PendingIntent.getActivity(ctx,2,Intent(ctx,MainActivity::class.java).setAction(LETTERS),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        manager.notify(2,NotificationCompat.Builder(ctx,"still_letters").setSmallIcon(R.drawable.still_notification)
            .setContentTitle("Still").setContentText(tr("Ein Brief von dir ist angekommen."))
            .setVisibility(NotificationCompat.VISIBILITY_SECRET).setAutoCancel(true).setContentIntent(pending).build())
        return Result.success()
    }
}
