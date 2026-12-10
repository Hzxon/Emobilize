package ayodong.emobilize.feature.auth.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ayodong.emobilize.R
import ayodong.emobilize.feature.auth.domain.AuthError
import ayodong.emobilize.feature.auth.domain.AuthOutcome
import ayodong.emobilize.feature.auth.domain.LoginUseCase
import ayodong.emobilize.feature.auth.domain.RegisterAccountUseCase
import ayodong.emobilize.feature.auth.domain.isEmail
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthPage { Login, Register }

enum class AuthMessage(@StringRes val res: Int) {
    EnterName(R.string.auth_error_enter_name),
    EnterEmail(R.string.auth_error_enter_email),
    InvalidEmail(R.string.auth_error_invalid_email),
    EnterPassword(R.string.auth_error_enter_password),
    ShortPassword(R.string.auth_error_short_password),
    ConfirmPassword(R.string.auth_error_confirm_password),
    PasswordMismatch(R.string.auth_error_password_mismatch),
    EmailTaken(R.string.auth_error_email_taken),
    WrongCredentials(R.string.auth_error_wrong_credentials),
    ConfirmEmail(R.string.auth_error_confirm_email),
    Offline(R.string.auth_error_offline),
}

data class AuthUiState(
    val page: AuthPage = AuthPage.Login,
    val signedIn: Boolean = false,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val confirm: String = "",
    val nameError: AuthMessage? = null,
    val emailError: AuthMessage? = null,
    val passwordError: AuthMessage? = null,
    val confirmError: AuthMessage? = null,
    val busy: Boolean = false,
)

class AuthViewModel(
    private val login: LoginUseCase,
    private val register: RegisterAccountUseCase,
) : ViewModel() {
    private val state = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = state.asStateFlow()

    fun showLogin() = showPage(AuthPage.Login)

    fun showRegister() = showPage(AuthPage.Register)

    fun updateName(value: String) = state.update { it.copy(name = value, nameError = null) }

    fun updateEmail(value: String) = state.update { it.copy(email = value, emailError = null) }

    fun updatePassword(value: String) = state.update { it.copy(password = value, passwordError = null) }

    fun updateConfirm(value: String) = state.update { it.copy(confirm = value, confirmError = null) }

    fun submit() {
        if (state.value.busy) return
        if (state.value.page == AuthPage.Login) submitLogin() else submitRegister()
    }

    fun submitLogin() {
        val current = state.value
        val checked = current.copy(
            emailError = emailProblem(current.email),
            passwordError = if (current.password.isEmpty()) AuthMessage.EnterPassword else null,
        )
        if (checked.emailError != null || checked.passwordError != null) {
            state.value = checked
            return
        }
        state.value = checked.copy(busy = true)
        viewModelScope.launch {
            state.value = when (val outcome = login(current.email, current.password)) {
                is AuthOutcome.Success -> checked.copy(signedIn = true)
                is AuthOutcome.Failure -> when (outcome.error) {
                    AuthError.ConfirmEmail -> checked.copy(emailError = message(outcome.error))
                    else -> checked.copy(passwordError = message(outcome.error))
                }
            }
        }
    }

    fun submitRegister() {
        val current = state.value
        val checked = current.copy(
            nameError = if (current.name.isBlank()) AuthMessage.EnterName else null,
            emailError = emailProblem(current.email),
            passwordError = when {
                current.password.isEmpty() -> AuthMessage.EnterPassword
                current.password.length < 6 -> AuthMessage.ShortPassword
                else -> null
            },
            confirmError = when {
                current.confirm.isEmpty() -> AuthMessage.ConfirmPassword
                current.confirm != current.password -> AuthMessage.PasswordMismatch
                else -> null
            },
        )
        if (checked.nameError != null || checked.emailError != null || checked.passwordError != null || checked.confirmError != null) {
            state.value = checked
            return
        }
        state.value = checked.copy(busy = true)
        viewModelScope.launch {
            state.value = when (val outcome = register(current.name, current.email, current.password)) {
                is AuthOutcome.Success -> checked.copy(signedIn = true)
                is AuthOutcome.Failure -> when (outcome.error) {
                    AuthError.EmailTaken, AuthError.InvalidEmail -> checked.copy(emailError = message(outcome.error))
                    AuthError.InvalidName -> checked.copy(nameError = message(outcome.error))
                    AuthError.ShortPassword, AuthError.WrongCredentials, AuthError.Offline ->
                        checked.copy(passwordError = message(outcome.error))
                    // The account exists but needs the link in the email before it can log in.
                    AuthError.ConfirmEmail -> showPageState(checked, AuthPage.Login).copy(emailError = message(outcome.error))
                }
            }
        }
    }

    private fun showPage(page: AuthPage) = state.update { showPageState(it, page) }

    private fun showPageState(current: AuthUiState, page: AuthPage) =
        current.copy(
            page = page,
            password = "",
            confirm = "",
            nameError = null,
            emailError = null,
            passwordError = null,
            confirmError = null,
        )

    private fun emailProblem(value: String): AuthMessage? {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return AuthMessage.EnterEmail
        if (!isEmail(trimmed)) return AuthMessage.InvalidEmail
        return null
    }

    private fun message(error: AuthError): AuthMessage = when (error) {
        AuthError.InvalidName -> AuthMessage.EnterName
        AuthError.InvalidEmail -> AuthMessage.InvalidEmail
        AuthError.ShortPassword -> AuthMessage.ShortPassword
        AuthError.EmailTaken -> AuthMessage.EmailTaken
        AuthError.WrongCredentials -> AuthMessage.WrongCredentials
        AuthError.ConfirmEmail -> AuthMessage.ConfirmEmail
        AuthError.Offline -> AuthMessage.Offline
    }
}
