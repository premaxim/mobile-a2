package de.hs.stoerungsmelder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

const val MAX_BESCHREIBUNG = 1000

data class UiZustand(
    val angemeldet: Boolean = false,
    val email: String = "",
    val laedt: Boolean = false,
    val meldungen: List<Meldung> = emptyList(),
    val hinweis: String = "",
)

class StoerungViewModel(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val api: BackendApi = BackendApi(),
) : ViewModel() {

    private val _zustand = MutableStateFlow(
        UiZustand(angemeldet = auth.currentUser != null, email = auth.currentUser?.email.orEmpty())
    )
    val zustand: StateFlow<UiZustand> = _zustand.asStateFlow()

    init {
        if (auth.currentUser != null) laden()
    }

    fun anmelden(email: String, passwort: String, neu: Boolean) = ausfuehren {
        val aufgabe = if (neu) auth.createUserWithEmailAndPassword(email.trim(), passwort)
        else auth.signInWithEmailAndPassword(email.trim(), passwort)
        try {
            aufgabe.warten()
        } catch (e: Exception) {
            throw ApiFehler(if (neu) "Registrierung fehlgeschlagen." else "Anmeldung fehlgeschlagen.")
        }
        _zustand.update { it.copy(angemeldet = true, email = auth.currentUser?.email.orEmpty()) }
        _zustand.update { it.copy(meldungen = api.eigeneMeldungen(token())) }
    }

    fun abmelden() {
        auth.signOut()
        _zustand.value = UiZustand()
    }

    fun laden() = ausfuehren {
        _zustand.update { it.copy(meldungen = api.eigeneMeldungen(token())) }
    }

    fun melden(beschreibung: String, beiErfolg: () -> Unit) = ausfuehren {
        val meldung = api.meldungSenden(token(), beschreibung.take(MAX_BESCHREIBUNG))
        val hinweis = if (meldung.kiStatus == "ok") "Vorschlag der KI: ${meldung.prioritaet}"
        else "Gespeichert, die KI konnte keine Priorität vorschlagen."
        _zustand.update { it.copy(meldungen = listOf(meldung) + it.meldungen, hinweis = hinweis) }
        beiErfolg()
    }

    /** Führt eine Aktion aus, sperrt dabei die Oberfläche und zeigt Fehler verständlich an. */
    private fun ausfuehren(aktion: suspend () -> Unit) {
        if (_zustand.value.laedt) return
        _zustand.update { it.copy(laedt = true, hinweis = "") }
        viewModelScope.launch {
            try {
                aktion()
            } catch (e: ApiFehler) {
                _zustand.update { it.copy(hinweis = e.message.orEmpty()) }
            } finally {
                _zustand.update { it.copy(laedt = false) }
            }
        }
    }

    private suspend fun token(): String {
        val nutzer = auth.currentUser ?: throw ApiFehler("Bitte anmelden.")
        return try {
            nutzer.getIdToken(false).warten().token ?: throw ApiFehler("Bitte erneut anmelden.")
        } catch (e: ApiFehler) {
            throw e
        } catch (e: Exception) {
            throw ApiFehler("Bitte erneut anmelden.")
        }
    }
}

private suspend fun <T> Task<T>.warten(): T = suspendCancellableCoroutine { fortsetzung ->
    addOnCompleteListener { aufgabe ->
        val fehler = aufgabe.exception
        if (fehler != null) fortsetzung.resumeWithException(fehler)
        else fortsetzung.resume(aufgabe.result)
    }
}
