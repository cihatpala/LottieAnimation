package com.cihat.egitim.lottieanimation.data.sync

import com.cihat.egitim.lottieanimation.data.local.LibraryDao
import com.cihat.egitim.lottieanimation.data.remote.toAppError
import com.cihat.egitim.lottieanimation.domain.model.UserAccount
import com.cihat.egitim.lottieanimation.domain.repository.SyncRepository
import com.cihat.egitim.lottieanimation.domain.repository.SyncStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException

/** Decides when to sync: on sign-in, when the app comes to the front and shortly after changes. */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SyncManager(
    private val engine: SyncEngine,
    private val dao: LibraryDao,
    private val user: StateFlow<UserAccount?>,
    private val scope: CoroutineScope
) : SyncRepository {

    private val mutex = Mutex()
    private val _status = MutableStateFlow<SyncStatus>(SyncStatus.SignedOut)
    override val status: StateFlow<SyncStatus> = _status

    fun start() {
        scope.launch {
            user.map { it?.uid }.distinctUntilChanged().collectLatest { uid ->
                if (uid == null) {
                    _status.value = SyncStatus.SignedOut
                    return@collectLatest
                }
                syncNow()
                dao.observeDirtyCount(uid)
                    .filter { it > 0 }
                    .debounce(CHANGE_DELAY_MS)
                    .collect { syncNow() }
            }
        }
    }

    override suspend fun syncNow(): Unit = mutex.withLock {
        val uid = user.value?.uid ?: return@withLock
        _status.value = SyncStatus.Running
        _status.value = try {
            engine.sync(uid)
            SyncStatus.Synced(System.currentTimeMillis())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SyncStatus.Failed(e.toAppError())
        }
    }

    /** Runs [block] while no sync can start, so deleted data is not uploaded again. */
    suspend fun <T> paused(block: suspend () -> T): T = mutex.withLock { block() }

    private companion object {
        const val CHANGE_DELAY_MS = 5_000L
    }
}
