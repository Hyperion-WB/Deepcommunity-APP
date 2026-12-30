package top.deepcommunity.app.ui.auth

import androidx.activity.ComponentActivity
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.Rule
import org.junit.Test
import retrofit2.Retrofit
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme

/** The real recovery form must use the single bounded glass-dialog scroll viewport. */
class PasswordRecoveryInteractionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun openScrollCancelAndReopenRecoveryDialogWithoutCrash() {
        val client = OkHttpClient()
        val retrofit = Retrofit.Builder().baseUrl("https://example.invalid/")
            .client(client)
            .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType()))
            .build()
        val vm = RecoveryViewModel(RegistrationRepository(retrofit, client))
        val opened = mutableStateOf(false)
        compose.setContent {
            DeepCommunityTheme {
                Button(onClick = { opened.value = true }) { Text("忘记密码") }
                if (opened.value) PasswordRecoveryDialog(
                    onClose = { opened.value = false },
                    openSite = { error("Unexpected outside navigation") },
                    onSuccess = { error("Unexpected password reset") },
                    vm = vm,
                )
            }
        }
        compose.onNodeWithText("忘记密码").performClick()
        compose.onNodeWithText("找回密码").assertExists()
        compose.onNodeWithText("注册邮箱").performScrollTo().assertExists()
        compose.onNodeWithText("确认新密码").performScrollTo().assertExists()
        compose.onNodeWithText("重置密码").assertIsNotEnabled()
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithText("找回密码").assertDoesNotExist()
        compose.onNodeWithText("忘记密码").performClick()
        compose.onNodeWithText("新密码").performScrollTo().assertExists()
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithText("找回密码").assertDoesNotExist()
    }
}
