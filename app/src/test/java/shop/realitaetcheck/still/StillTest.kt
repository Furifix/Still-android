package shop.realitaetcheck.still

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import javax.crypto.AEADBadTagException

class StillTest {
    @Test fun encryptedBackupRoundTripsAcrossIndependentReads() {
        val content = "Still · Umlaute und Zeilen\nHeute blieb ich in Ruhe am Fenster."
        val password = "ein synthetisches Passwort".toCharArray()
        val first = Backup.encrypt(content.toByteArray(),password)
        val second = Backup.encrypt(content.toByteArray(),password)
        assertFalse(first.contentEquals(second))
        assertFalse(first.decodeToString().contains(content))
        assertEquals(content,Backup.decrypt(first,password).decodeToString())
    }

    @Test fun encryptedBackupRejectsWrongPasswordAndTamperedPayload() {
        val password = "ein synthetisches Passwort".toCharArray()
        val bytes = Backup.encrypt("Beispiel".toByteArray(),password)
        assertThrows(AEADBadTagException::class.java) {
            Backup.decrypt(bytes,"anderes Passwort".toCharArray())
        }
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        assertThrows(AEADBadTagException::class.java) { Backup.decrypt(bytes,password) }
    }

    @Test fun boundedReadRejectsOversizeInput() {
        val data = ByteArray(9) { it.toByte() }
        assertArrayEquals(data,ByteArrayInputStream(data).readBounded(9))
        assertThrows(IllegalArgumentException::class.java) {
            ByteArrayInputStream(data).readBounded(8)
        }
    }

    @Test fun localFollowUpReferencesExplicitTopicAndThenVaries() {
        val body = "Heute war ich im Wald spazieren."
        assertTrue(localFollowUp(body,0).contains("draußen"))
        assertNotEquals(localFollowUp(body,0),localFollowUp(body,1))
        assertTrue(localFollowUp("",0).isNotBlank())
    }

    @Test fun providerFeedbackDoesNotEchoPrivateRequestContext() {
        assertEquals("Der Anbieter hat nicht rechtzeitig geantwortet.",
            providerError(java.net.SocketTimeoutException("private synthetic context")))
        assertEquals("Keine Verbindung zum ausgewählten Anbieter.",providerError(Exception("private synthetic context")))
    }
}
