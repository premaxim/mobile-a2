package de.hs.stoerungsmelder

import android.os.Bundle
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                StoerungsmelderApp()
            }
        }
    }
}

@Composable
fun StoerungsmelderApp(vm: StoerungViewModel = viewModel()) {
    val zustand by vm.zustand.collectAsStateWithLifecycle()
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            Text("Störungsmelder", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(12.dp))
            if (zustand.angemeldet) {
                MeldenBereich(zustand, vm)
            } else {
                AnmeldeBereich(zustand, vm)
            }
        }
    }
}

@Composable
fun AnmeldeBereich(zustand: UiZustand, vm: StoerungViewModel) {
    var email by rememberSaveable { mutableStateOf("") }
    var passwort by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(
        value = email,
        onValueChange = { email = it },
        label = { Text("E-Mail") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = passwort,
        onValueChange = { passwort = it },
        label = { Text("Passwort (mind. 6 Zeichen)") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(12.dp))
    val eingabeOk = email.isNotBlank() && passwort.length >= 6 && !zustand.laedt
    Row(verticalAlignment = Alignment.CenterVertically) {
        Button(onClick = { vm.anmelden(email, passwort, neu = false) }, enabled = eingabeOk) {
            Text("Anmelden")
        }
        Spacer(Modifier.width(8.dp))
        OutlinedButton(onClick = { vm.anmelden(email, passwort, neu = true) }, enabled = eingabeOk) {
            Text("Registrieren")
        }
        if (zustand.laedt) {
            Spacer(Modifier.width(12.dp))
            CircularProgressIndicator(modifier = Modifier.width(24.dp).height(24.dp))
        }
    }
    Spacer(Modifier.height(8.dp))
    Text(zustand.hinweis)
}

@Composable
fun MeldenBereich(zustand: UiZustand, vm: StoerungViewModel) {
    var beschreibung by rememberSaveable { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(zustand.email, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        TextButton(onClick = { vm.abmelden() }, enabled = !zustand.laedt) { Text("Abmelden") }
    }
    OutlinedTextField(
        value = beschreibung,
        onValueChange = { beschreibung = it.take(MAX_BESCHREIBUNG) },
        label = { Text("Was ist kaputt?") },
        supportingText = { Text("${beschreibung.length} / $MAX_BESCHREIBUNG") },
        modifier = Modifier.fillMaxWidth(),
        minLines = 3
    )
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Button(
            onClick = { vm.melden(beschreibung) { beschreibung = "" } },
            enabled = beschreibung.trim().length >= 3 && !zustand.laedt
        ) {
            Text("Melden")
        }
        Spacer(Modifier.width(8.dp))
        OutlinedButton(onClick = { vm.laden() }, enabled = !zustand.laedt) { Text("Aktualisieren") }
        if (zustand.laedt) {
            Spacer(Modifier.width(12.dp))
            CircularProgressIndicator(modifier = Modifier.width(24.dp).height(24.dp))
        }
    }
    Spacer(Modifier.height(8.dp))
    Text(zustand.hinweis)
    Spacer(Modifier.height(12.dp))
    Text("Meine Meldungen", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(zustand.meldungen, key = { it.id }) { m -> MeldungKarte(m) }
    }
}

@Composable
fun MeldungKarte(m: Meldung) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            val prioritaet = if (m.prioritaet == "unbewertet") "unbewertet (KI nicht verfügbar)" else m.prioritaet
            Text("Priorität: $prioritaet", style = MaterialTheme.typography.titleSmall)
            if (m.begruendung.isNotBlank()) {
                Text(m.begruendung, style = MaterialTheme.typography.bodySmall)
            }
            Text(m.beschreibung)
            Text(m.erstellt.take(16).replace('T', ' '), style = MaterialTheme.typography.bodySmall)
        }
    }
}
