package com.cihat.egitim.lottieanimation.data.repository

import com.cihat.egitim.lottieanimation.data.local.LibraryDao
import com.cihat.egitim.lottieanimation.data.sync.SyncManager
import com.cihat.egitim.lottieanimation.domain.repository.AuthRepository
import com.cihat.egitim.lottieanimation.domain.repository.SocialRepository
import com.cihat.egitim.lottieanimation.domain.repository.SyncRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Account steps that touch more than one repository. */
class AccountManager(
    private val auth: AuthRepository,
    private val social: SocialRepository,
    private val sync: SyncManager,
    private val dao: LibraryDao,
    private val scope: CoroutineScope
) : SyncRepository by sync {

    fun start() {
        sync.start()
        scope.launch {
            auth.user.filterNotNull().collect {
                try {
                    social.ensureProfile(it)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Offline or not set up yet. It runs again at the next start and before sharing.
                }
            }
        }
    }

    /** The library stays on the phone under this account and comes back with the next sign-in. */
    suspend fun signOut() {
        sync.syncNow()
        auth.signOut()
    }

    /** Deletes the account and everything it owns, on the server and on this phone. */
    suspend fun deleteAccount() {
        val uid = auth.user.value?.uid ?: return
        auth.requireRecentLogin()
        sync.paused {
            social.deleteAllUserData()
            dao.removeAllOf(uid)
            auth.deleteAccount()
        }
    }
}
