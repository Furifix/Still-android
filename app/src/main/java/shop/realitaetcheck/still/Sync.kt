package shop.realitaetcheck.still

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

// Prepared, not connected. Everything here works without a server and is tested against one made up in the tests.

/** What a server would ever see of an entry: an id nobody can guess, a time, and bytes it cannot read. */
internal class SealedRecord(val id: String,val updated: Long,val gone: Boolean,val payload: ByteArray)
internal enum class SignIn(val label: String) { EMAIL("Mit E-Mail"),GOOGLE("Mit Google"),PHONE("Mit Telefonnummer") }

/** The only door to a server. An implementation signs somebody in and moves sealed records, and it never holds a key. */
internal interface SyncGateway {
    val ways: Set<SignIn>
    suspend fun wrappedKey(): ByteArray?
    suspend fun keepWrappedKey(bytes: ByteArray)
    suspend fun pull(): List<SealedRecord>
    suspend fun push(records: List<SealedRecord>)
}
/** Until there is a server nobody can sign in, and the page says so. */
internal object NoServer : SyncGateway {
    override val ways=emptySet<SignIn>()
    override suspend fun wrappedKey(): ByteArray?=null
    override suspend fun keepWrappedKey(bytes: ByteArray)=error("no server")
    override suspend fun pull(): List<SealedRecord> =error("no server")
    override suspend fun push(records: List<SealedRecord>)=error("no server")
}

/** Seals on the device with a key of 256 random bits. The server only keeps that key wrapped in the person's own recovery password. */
internal class SyncSeal(private val key: ByteArray) {
    init { require(key.size==32) }
    private fun about(id: String,updated: Long,gone: Boolean)="still-sync-1|$id|$updated|$gone".toByteArray()
    fun seal(note: Note): SealedRecord = record(note.id,note.updated,false,note.json().toString().toByteArray())
    fun tomb(id: String,at: Long): SealedRecord = record(id,at,true,ByteArray(0))
    private fun record(id: String,updated: Long,gone: Boolean,clear: ByteArray): SealedRecord {
        val nonce=ByteArray(12).also(SecureRandom()::nextBytes)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,nonce)); updateAAD(about(id,updated,gone)) }
        return SealedRecord(id,updated,gone,nonce+cipher.doFinal(clear))
    }
    /** Fails when a single bit, the id, the time or the kind of the record was changed on the way. */
    fun open(record: SealedRecord): Note? {
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,record.payload,0,12)); updateAAD(about(record.id,record.updated,record.gone)) }
        val clear=cipher.doFinal(record.payload,12,record.payload.size-12)
        return if(record.gone) null else Note.read(org.json.JSONObject(clear.decodeToString()))
    }
    companion object {
        fun fresh()=ByteArray(32).also(SecureRandom()::nextBytes)
        fun wrap(key: ByteArray,password: CharArray)=Backup.encrypt(key,password)
        fun unwrap(bytes: ByteArray,password: CharArray)=Backup.decrypt(bytes,password)
    }
}

internal class Merge(val keep: List<Note>,val remove: Set<String>,val send: List<SealedRecord>)
/**
 * Brings two journals together. The later version of an entry wins. [last] is when this device last did this: if both sides
 * changed an entry since then, the earlier version is kept as an entry of its own, so no written word is ever lost.
 */
internal fun merge(local: List<Note>,tombs: Map<String,Long>,remote: List<SealedRecord>,last: Long,seal: SyncSeal): Merge {
    val keep=ArrayList<Note>(); val remove=HashSet<String>(); val send=ArrayList<SealedRecord>()
    val there=remote.associateBy { it.id }; val here=local.associateBy { it.id }
    fun copy(note: Note) { val id=java.util.UUID.nameUUIDFromBytes("${note.id}|${note.updated}".toByteArray()).toString()
        if(id !in here && id !in there) { val other=note.copy(id=id); keep+=other; send+=seal.seal(other) } }
    for(id in here.keys+there.keys+tombs.keys) {
        val mine=here[id]; val far=there[id]; val gone=tombs[id]
        when {
            mine!=null && far==null -> send+=seal.seal(mine)
            mine!=null && far!=null && mine.updated!=far.updated -> {
                val both=mine.updated>last && far.updated>last
                if(mine.updated>far.updated) { if(both && !far.gone) seal.open(far)?.let { if(it.body!=mine.body) copy(it) }; send+=seal.seal(mine) }
                else if(far.gone) { seal.open(far); if(both) copy(mine); remove+=id }
                else seal.open(far)?.let { if(both && it.body!=mine.body) copy(mine); keep+=it }
            }
            mine==null && far!=null && !far.gone -> if(gone!=null && gone>=far.updated) send+=seal.tomb(id,gone) else seal.open(far)?.let(keep::add)
            mine==null && far==null && gone!=null -> send+=seal.tomb(id,gone)
        }
    }
    return Merge(keep,remove,send)
}

@Composable internal fun ColumnScope.AccountPage(gateway: SyncGateway=NoServer) {
    Title(tr("Konto und Sync"),Modifier.padding(top=8.dp,bottom=10.dp))
    Body(tr("Dein Journal auf mehreren Geräten. Diese Funktion ist vorbereitet, aber noch nicht verfügbar. Bis dahin braucht Still kein Konto."),Modifier.padding(bottom=14.dp),color=Ink)
    SignIn.entries.forEachIndexed { i,way -> RowLink(tr(way.label),if(way in gateway.ways) "" else tr("Noch nicht verfügbar"),line=i>0,enabled=way in gateway.ways,arrow=if(way in gateway.ways) "chevron" else null) {} }
    Section(tr("So wird es geschützt sein"))
    listOf(tr("Verschlüsselt wird auf deinem Gerät, bevor etwas hinausgeht."),tr("Den Schlüssel bewahrst nur du. Ohne dein Passwort kann auch der Server nichts lesen."),
        tr("Hast du auf zwei Geräten geschrieben, bleiben beide Fassungen erhalten.")).forEach { Row(Modifier.padding(vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)) { Glyph("check",color=Accent,size=20.dp); Body(it,Modifier.weight(1f)) } }
    Body(tr("Bis dahin nimmst du dein Journal mit der verschlüsselten Sicherung mit."),Modifier.padding(top=12.dp))
}
