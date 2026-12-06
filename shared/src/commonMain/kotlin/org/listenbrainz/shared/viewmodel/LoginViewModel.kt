package org.listenbrainz.shared.viewmodel

import org.listenbrainz.shared.ui.components.snackbar.SnackbarMessage
import org.listenbrainz.shared.model.ResponseError
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.listenbrainz.shared.repository.AppPreferences
import org.listenbrainz.shared.repository.listens.ListensRepository
import org.listenbrainz.shared.ui.screens.onboarding.auth.login.LoginState
import org.listenbrainz.shared.ui.screens.onboarding.auth.login.LoginUiState
import org.listenbrainz.shared.util.Log

class LoginViewModel(
    private val listensRepository: ListensRepository,
    private val appPreferences: AppPreferences,
    private val ioDispatcher: CoroutineDispatcher,
    private val logger: Log = Log
) : BaseViewModel<LoginUiState, ResponseError, SnackbarMessage>() {

    private val TAG = "LoginViewModel"
    private val loginUiState = MutableStateFlow(LoginUiState())

    override val uiState: StateFlow<LoginUiState> = createUiStateFlow()

    override fun createUiStateFlow(): StateFlow<LoginUiState> {
        return combine(loginUiState)
        {
            it[0]
        }.stateIn(viewModelScope, initialValue = LoginUiState(), started = SharingStarted.Lazily)
    }

    fun setToken(token: String) {
        loginUiState.update {
            it.copy(
                token = token,
                errorMessage = null,
            )
        }
    }
    private fun setError(message: String) {
        loginUiState.update {
            it.copy(
                loginState = LoginState.Error(message),
                errorMessage = message
            )
        }
    }

    /** Verifies and saves a token read from the website. */
    fun submitToken(token: String, onLoginFinished: () -> Unit) {
        setToken(token)
        submitToken(onLoginFinished)
    }

    fun submitToken(onLoginFinished: () -> Unit) {
        val token = uiState.value.token.trim()

        if (token.isBlank()) {
            setError("Token cannot be empty")
            return
        }
        if (uiState.value.loginState is LoginState.VerifyingToken) {
            return
        }

        loginUiState.update {
            it.copy(
                loginState = LoginState.VerifyingToken,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            try {
                val result = withContext(ioDispatcher) {
                    listensRepository.validateToken(token)
                }
                val validation = result.data
                val username = validation?.username

                when {
                    result.isFailed -> {
                        val errorMessage = result.error?.actualResponse?.takeIf { it.isNotBlank() && it != "null" }
                            ?: result.error?.genericToast
                            ?: "Login failed. Please try again."
                        logger.e("Token validation request failed: $errorMessage", tag = TAG)
                        setError(errorMessage)
                    }

                    validation == null || !validation.valid -> {
                        val errorMessage = validation?.message?.takeIf { it.isNotBlank() }
                            ?: "Invalid token. Please check and try again."
                        logger.e("Token validation failed: $errorMessage", tag = TAG)
                        setError(errorMessage)
                    }

                    username.isNullOrEmpty() -> {
                        logger.e("Token validation returned no username", tag = TAG)
                        setError("Couldn't find the account for this token. Please try again.")
                    }

                    else -> {
                        appPreferences.username.set(username)
                        appPreferences.lbAccessToken.set(token)
                        loginUiState.update {
                            it.copy(loginState = LoginState.Success("Login successful"))
                        }
                        onLoginFinished()
                    }
                }
            } catch (e: Exception) {
                setError("Login failed: ${e.message}")
            }
        }
    }
}
