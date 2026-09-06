package com.shzm

import android.app.Application
import com.shzm.audio.AudioRecorder
import com.shzm.data.local.AppDatabase
import com.shzm.data.local.SecureTokenStorage
import com.shzm.data.remote.NetworkClient
import com.shzm.data.repository.AuthRepositoryImpl
import com.shzm.data.repository.HistoryRepositoryImpl
import com.shzm.data.repository.RecognitionRepositoryImpl
import com.shzm.domain.repository.AuthRepository
import com.shzm.domain.repository.HistoryRepository
import com.shzm.domain.repository.RecognitionRepository
import com.shzm.domain.usecase.*

class ShzmApplication : Application() {

    lateinit var secureTokenStorage: SecureTokenStorage
        private set
    lateinit var appDatabase: AppDatabase
        private set
    lateinit var networkClient: NetworkClient
        private set
    lateinit var audioRecorder: AudioRecorder
        private set

    lateinit var recognitionRepository: RecognitionRepository
        private set
    lateinit var authRepository: AuthRepository
        private set
    lateinit var historyRepository: HistoryRepository
        private set

    lateinit var recognizeAudioUseCase: RecognizeAudioUseCase
        private set
    lateinit var getHistoryUseCase: GetHistoryUseCase
        private set
    lateinit var deleteHistoryUseCase: DeleteHistoryUseCase
        private set
    lateinit var clearHistoryUseCase: ClearHistoryUseCase
        private set
    lateinit var syncHistoryUseCase: SyncHistoryUseCase
        private set
    lateinit var loginUseCase: LoginUseCase
        private set
    lateinit var registerUseCase: RegisterUseCase
        private set
    lateinit var logoutUseCase: LogoutUseCase
        private set
    lateinit var getTokensUseCase: GetTokensUseCase
        private set
    lateinit var getUserProfileUseCase: GetUserProfileUseCase
        private set
    lateinit var getUserFlowUseCase: GetUserFlowUseCase
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        secureTokenStorage = SecureTokenStorage(this)
        appDatabase = AppDatabase.getInstance(this)
        networkClient = NetworkClient(secureTokenStorage)
        audioRecorder = AudioRecorder()

        recognitionRepository = RecognitionRepositoryImpl(networkClient)
        authRepository = AuthRepositoryImpl(networkClient, secureTokenStorage)
        historyRepository = HistoryRepositoryImpl(appDatabase.recognitionHistoryDao(), networkClient)

        recognizeAudioUseCase = RecognizeAudioUseCase(recognitionRepository, historyRepository)
        getHistoryUseCase = GetHistoryUseCase(historyRepository)
        deleteHistoryUseCase = DeleteHistoryUseCase(historyRepository)
        clearHistoryUseCase = ClearHistoryUseCase(historyRepository)
        syncHistoryUseCase = SyncHistoryUseCase(historyRepository)
        loginUseCase = LoginUseCase(authRepository)
        registerUseCase = RegisterUseCase(authRepository)
        logoutUseCase = LogoutUseCase(authRepository)
        getTokensUseCase = GetTokensUseCase(authRepository)
        getUserProfileUseCase = GetUserProfileUseCase(authRepository)
        getUserFlowUseCase = GetUserFlowUseCase(authRepository)
    }

    companion object {
        lateinit var instance: ShzmApplication
            private set
    }
}
