package com.cihat.egitim.lottieanimation.di

import android.content.Context
import com.cihat.egitim.lottieanimation.R
import com.cihat.egitim.lottieanimation.data.auth.FirebaseAuthRepository
import com.cihat.egitim.lottieanimation.data.auth.GoogleIdTokenProvider
import com.cihat.egitim.lottieanimation.data.local.AppDatabase
import com.cihat.egitim.lottieanimation.data.remote.FirestoreLibraryRemote
import com.cihat.egitim.lottieanimation.data.remote.FirestoreSocialRepository
import com.cihat.egitim.lottieanimation.data.repository.AccountManager
import com.cihat.egitim.lottieanimation.data.repository.LocalSettingsRepository
import com.cihat.egitim.lottieanimation.data.repository.OfflineLibraryRepository
import com.cihat.egitim.lottieanimation.data.sync.SyncEngine
import com.cihat.egitim.lottieanimation.data.sync.SyncManager
import com.cihat.egitim.lottieanimation.domain.repository.AuthRepository
import com.cihat.egitim.lottieanimation.domain.repository.LibraryRepository
import com.cihat.egitim.lottieanimation.domain.repository.SettingsRepository
import com.cihat.egitim.lottieanimation.domain.repository.SocialRepository
import com.cihat.egitim.lottieanimation.ui.common.Messages
import com.cihat.egitim.lottieanimation.ui.common.PostChanges
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Creates every long lived object once. The only place that knows the concrete classes. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val database = AppDatabase.create(appContext)
    private val firestore = FirebaseFirestore.getInstance()

    val auth: AuthRepository = FirebaseAuthRepository(
        FirebaseAuth.getInstance(),
        GoogleIdTokenProvider(appContext, appContext.getString(R.string.default_web_client_id))
    )

    val library: LibraryRepository = OfflineLibraryRepository(
        db = database,
        owner = auth.user.map { it?.uid.orEmpty() }
            .stateIn(scope, SharingStarted.Eagerly, auth.user.value?.uid.orEmpty())
    )

    val social: SocialRepository = FirestoreSocialRepository(firestore, auth.user)

    val settings: SettingsRepository = LocalSettingsRepository(database.settingsDao())

    val messages = Messages()
    val postChanges = PostChanges()

    val account = AccountManager(
        auth = auth,
        social = social,
        sync = SyncManager(
            SyncEngine(database, FirestoreLibraryRemote(firestore)),
            database.libraryDao(),
            auth.user,
            scope
        ),
        dao = database.libraryDao(),
        scope = scope
    )
}
