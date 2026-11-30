package de.hs.stoerungsmelder

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Meldung(
    val id: String,
    val beschreibung: String,
    val prioritaet: String,
    val kiStatus: String,
    val begruendung: String,
    val erstellt: String,
)

/** Fehler mit einer Meldung, die der Person angezeigt werden kann. */
class ApiFehler(message: String) : Exception(message)

/** Zugriff auf das eigene Backend. Der KI-Dienst wird nie direkt aufgerufen. */
class BackendApi(private val basisUrl: String = BuildConfig.SERVER_URL) {

    suspend fun meldungSenden(idToken: String, beschreibung: String): Meldung = withContext(Dispatchers.IO) {
        val body = JSONObject().put("beschreibung", beschreibung).toString()
        val antwort = anfrage("POST", "/meldungen", idToken, body)
        meldungAus(JSONObject(antwort))
    }

    suspend fun eigeneMeldungen(idToken: String): List<Meldung> = withContext(Dispatchers.IO) {
        val json = JSONArray(anfrage("GET", "/meldungen", idToken, null))
        (0 until json.length()).map { meldungAus(json.getJSONObject(it)) }
    }

    private fun anfrage(methode: String, pfad: String, idToken: String, body: String?): String {
        val con = URL(basisUrl + pfad).openConnection() as HttpURLConnection
        try {
            con.requestMethod = methode
            con.connectTimeout = 5_000
            con.readTimeout = 30_000 // Backend wartet höchstens 20 s auf das Modell
            con.setRequestProperty("Authorization", "Bearer $idToken")
            con.setRequestProperty("Accept", "application/json")
            if (body != null) {
                con.doOutput = true
                con.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                con.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = con.responseCode
            if (code in 200..299) return con.inputStream.bufferedReader().readText()
            throw ApiFehler(
                when (code) {
                    401 -> "Bitte erneut anmelden."
                    422 -> "Die Beschreibung ist zu kurz oder zu lang."
                    429 -> "Zu viele Meldungen. Bitte später erneut versuchen."
                    else -> "Der Server antwortet nicht wie erwartet ($code)."
                }
            )
        } catch (e: ApiFehler) {
            throw e
        } catch (e: java.net.SocketTimeoutException) {
            throw ApiFehler("Zeitüberschreitung. Bitte später erneut versuchen.")
        } catch (e: java.io.IOException) {
            throw ApiFehler("Server nicht erreichbar.")
        } finally {
            con.disconnect()
        }
    }

    private fun meldungAus(o: JSONObject) = Meldung(
        id = o.getString("id"),
        beschreibung = o.getString("beschreibung"),
        prioritaet = o.getString("prioritaet"),
        kiStatus = o.optString("ki_status"),
        begruendung = o.optString("begruendung"),
        erstellt = o.optString("erstellt"),
    )
}
