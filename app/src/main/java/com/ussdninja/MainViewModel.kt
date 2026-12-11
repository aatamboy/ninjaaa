package com.ussdninja

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {
    // If Room itself fails to even open (corrupt file, disk full) we still want Reply/Last/
    // Runner-settings UI to keep working — only the Numbers card degrades.
    private val dao = runCatching { NinjaDb.get(app).numbers() }.getOrNull()
    val dbHealthy get() = dao != null

    // Text drafts live here so they survive rotation without bundle-size limits.
    var bulkDraft by mutableStateOf("")
    var queryText by mutableStateOf("")
    private val queryFlow = snapshotFlow { queryText.trim() }

    val count: StateFlow<Int> = (dao?.count() ?: flowOf(0))
        .catch { emit(0) }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)
    val results: StateFlow<List<NumberEntity>> = queryFlow.debounce(120)
        .flatMapLatest { dao?.search(it)?.catch { e -> emit(emptyList()) } ?: flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val matches: StateFlow<Int> = queryFlow
        .flatMapLatest { dao?.countMatching(it)?.catch { e -> emit(0) } ?: flowOf(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages = _messages.asSharedFlow()
    fun say(s: String) { _messages.tryEmit(s) }

    // ---------------- numbers (6 digits exactly) ----------------
    /** Returns true if the input was accepted for processing (so the UI can clear the field). */
    fun addNumbers(raw: String, bulk: Boolean = false): Boolean {
        val dao = this.dao ?: run { say("Vault is offline (storage fault). Try restarting the app."); return false }
        val toks = Validate.tokens(raw)
        if (toks.isEmpty()) { say(Jokes.emptyField.random()); return false }
        if (toks.size == 1 && !bulk) {
            Validate.sixError(toks[0])?.let { say(it); return false }
        }
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val sixes = toks.filter { Validate.isSix(it) }
                val valid = sixes.distinct()
                val invalid = toks.size - sixes.size
                val ids = if (valid.isEmpty()) emptyList() else dao.insertAll(valid.map { NumberEntity(value = it) })
                val added = ids.count { it != -1L }
                val dups = (sixes.size - valid.size) + (valid.size - added)
                if (toks.size == 1) {
                    say(if (added == 1) Jokes.addedOne.random() else Jokes.dup.random())
                } else {
                    say("Imported $added 🥷 · $dups duplicate(s) yeeted · $invalid rejected (not exactly 6 digits)")
                }
            } catch (e: Exception) {
                say("${ErrorKit.emoji(ErrorKind.STORAGE_FAULT)} ${ErrorKit.explain(ErrorKind.STORAGE_FAULT)}")
            }
        }
        return true
    }

    fun deleteNumber(id: Long) {
        val dao = this.dao ?: return
        viewModelScope.launch(Dispatchers.Default) { runCatching { dao.delete(id) } }
    }
    fun clearAll() {
        val dao = this.dao ?: run { say("Vault is offline — nothing to clear."); return }
        viewModelScope.launch(Dispatchers.Default) {
            runCatching { dao.clear(); say(Jokes.cleared.random()) }
                .onFailure { say("${ErrorKit.emoji(ErrorKind.STORAGE_FAULT)} ${ErrorKit.explain(ErrorKind.STORAGE_FAULT)}") }
        }
    }
    fun deleteMatching() {
        val dao = this.dao ?: return
        val q = queryText.trim()
        if (q.isEmpty()) return
        viewModelScope.launch(Dispatchers.Default) {
            runCatching { dao.deleteMatching(q); say("Matches deleted. Poof. 💨") }
                .onFailure { say("${ErrorKit.emoji(ErrorKind.STORAGE_FAULT)} ${ErrorKit.explain(ErrorKind.STORAGE_FAULT)}") }
        }
    }

    // ---------------- rebly_number (exactly 4 digits, ONE slot) ----------------
    fun saveReply(raw: String): Boolean {
        val toks = Validate.tokens(raw)
        if (toks.isEmpty()) { say(Jokes.emptyField.random()); return false }
        if (toks.size > 1) { say(Jokes.multiReply.random()); return false }
        Validate.replyError(toks[0])?.let { say(it); return false }
        val had = Store.reply.value
        Store.setReply(toks[0])
        say(when (had) { null -> Jokes.replySaved; toks[0] -> Jokes.replySame; else -> Jokes.replyUpdated }.random())
        return true
    }
    fun deleteReply() {
        if (Store.reply.value == null) { say(Jokes.noSlotToDelete.random()); return }
        Store.setReply(null); say(Jokes.replyDeleted.random())
    }

    // ---------------- last-number (length > 3, ONE slot) ----------------
    fun saveLast(raw: String): Boolean {
        val toks = Validate.tokens(raw)
        if (toks.isEmpty()) { say(Jokes.emptyField.random()); return false }
        if (toks.size > 1) { say(Jokes.multiLast.random()); return false }
        Validate.lastError(toks[0])?.let { say(it); return false }
        val had = Store.last.value
        Store.setLast(toks[0])
        say(when (had) { null -> Jokes.lastSaved; toks[0] -> Jokes.lastSame; else -> Jokes.lastUpdated }.random())
        return true
    }
    fun deleteLast() {
        if (Store.last.value == null) { say(Jokes.noSlotToDelete.random()); return }
        Store.setLast(null); say(Jokes.lastDeleted.random())
    }

    // ---------------- runner ----------------
    fun start(roundsRaw: String) {
        val r = roundsRaw.trim().toIntOrNull()
        if (r == null || r < 1) { say(Jokes.noRounds.random()); return }
        if (r > 9999) { say(Jokes.roundsTooBig.random()); return }
        if (count.value == 0) { say(Jokes.noNumbers.random()); return }
        Store.setRounds(r.toString())
        say(RunnerEngine.start(r) ?: Jokes.start.random())
    }
    fun pause() { RunnerEngine.pause(); say(Jokes.pausing.random()) }
    fun resume() { RunnerEngine.resume(); say(Jokes.resume.random()) }
    fun cancel() { RunnerEngine.cancel(); say(Jokes.cancel.random()) }
}
