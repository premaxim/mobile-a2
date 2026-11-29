package de.hs.stoerungsmelder

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Meldung(val id: String, val beschreibung: String, val prioritaet: String, val erstellt: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                StoerungsmelderScreen()
            }
        }
    }
}

@Composable
fun StoerungsmelderScreen() {
    var beschreibung by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    val meldungen = remember { mutableStateListOf<Meldung>() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        try {
            meldungen.clear()
            meldungen.addAll(Api.ladeMeldungen())
        } catch (e: Exception) {
            status = "Fehler beim Laden: ${e.message}"
        }
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            Text("Störungsmelder", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = beschreibung,
                onValueChange = { beschreibung = it },
                label = { Text("Was ist kaputt?") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    scope.launch {
                        try {
                            status = "KI schätzt Priorität ..."
                            val prioritaet = Api.prioritaetVorschlagen(beschreibung)
                            status = "Vorschlag der KI: $prioritaet"
                            Api.meldungSenden(beschreibung, prioritaet)
                            beschreibung = ""
                            meldungen.clear()
                            meldungen.addAll(Api.ladeMeldungen())
                        } catch (e: Exception) {
                            Log.e("Stoerungsmelder", "Fehler", e)
                            status = "Fehler: ${e.message}"
                        }
                    }
                },
                enabled = beschreibung.isNotBlank()
            ) {
                Text("Melden")
            }
            Spacer(Modifier.height(8.dp))
            Text(status)
            Spacer(Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(meldungen.reversed()) { m ->
                    MeldungKarte(m)
                }
            }
        }
    }
}

@Composable
fun MeldungKarte(m: Meldung) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row {
                Text("Priorität: ${m.prioritaet}", style = MaterialTheme.typography.titleSmall)
            }
            Text(m.beschreibung)
            Text(m.erstellt, style = MaterialTheme.typography.bodySmall)
        }
    }
}

object Api {

    suspend fun prioritaetVorschlagen(beschreibung: String): String = withContext(Dispatchers.IO) {
        val prompt = "Du bist ein Assistent für Störungsmeldungen. Schätze die Priorität der folgenden " +
            "Störung ein und antworte nur mit einem Wort: hoch, mittel oder niedrig.\n\nStörung: $beschreibung"

        val body = JSONObject()
            .put("model", BuildConfig.GEMINI_MODEL)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))

        val url = URL(BuildConfig.GEMINI_BASE_URL + "chat/completions")
        val con = url.openConnection() as HttpURLConnection
        con.requestMethod = "POST"
        con.setRequestProperty("Content-Type", "application/json")
        con.setRequestProperty("Authorization", "Bearer ${BuildConfig.GEMINI_API_KEY}")
        con.doOutput = true
        con.outputStream.use { it.write(body.toString().toByteArray()) }

        val antwort = con.inputStream.bufferedReader().readText()
        Log.d("Stoerungsmelder", "Gemini-Antwort: $antwort")
        val text = JSONObject(antwort)
            .getJSONArray("choices").getJSONObject(0)
            .getJSONObject("message").getString("content")
        text.trim().lowercase()
    }

    suspend fun meldungSenden(beschreibung: String, prioritaet: String) = withContext(Dispatchers.IO) {
        val body = JSONObject().put("beschreibung", beschreibung).put("prioritaet", prioritaet)
        val con = URL(BuildConfig.SERVER_URL + "/meldungen").openConnection() as HttpURLConnection
        con.requestMethod = "POST"
        con.setRequestProperty("Content-Type", "application/json")
        con.doOutput = true
        con.outputStream.use { it.write(body.toString().toByteArray()) }
        con.inputStream.bufferedReader().readText()
    }

    suspend fun ladeMeldungen(): List<Meldung> = withContext(Dispatchers.IO) {
        val con = URL(BuildConfig.SERVER_URL + "/meldungen").openConnection() as HttpURLConnection
        val json = JSONArray(con.inputStream.bufferedReader().readText())
        (0 until json.length()).map { i ->
            val o = json.getJSONObject(i)
            Meldung(o.getString("id"), o.getString("beschreibung"), o.getString("prioritaet"), o.getString("erstellt"))
        }
    }
}
