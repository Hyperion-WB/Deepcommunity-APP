package top.deepcommunity.app.ui.chat

import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassWaitingMark
import top.deepcommunity.app.data.repository.ChatRepository

/**
 * Only render a challenge explicitly offered by the server. Ignoring the
 * prompt is always permitted: the short cooldown will expire by itself.
 * The clock stays in this small composable to avoid re-rendering the game's
 * history on every progress tick.
 */
@Composable
internal fun IdiomFairPlayPanel(
    roomId: String,
    cooldown: IdiomCooldown,
    chatRepository: ChatRepository,
    verifying: Boolean,
    verificationHint: String?,
    onVerify: (String, String) -> Unit
) {
    var nowMs by remember(cooldown.deadlineMs) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(cooldown.deadlineMs) {
        while (true) {
            nowMs = SystemClock.elapsedRealtime()
            if (!cooldown.active(nowMs)) break
            delay(100)
        }
    }
    val remaining = cooldown.remainingMs(nowMs)
    if (remaining <= 0) return
    val seconds = ((remaining + 999) / 1000).toInt()
    val total = cooldown.totalSeconds.coerceAtLeast(1)
    val progress = (remaining / (total * 1000f)).coerceIn(0f, 1f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .7f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("短暂冷却", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
            Text("${seconds} 秒", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
        }
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        Text(
            "本次未计为答错，已有积分和经验不受影响。等待结束即可继续。",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp
        )
        cooldown.validChallenge(nowMs)?.let { challengeId ->
            Text("公平游戏校验（可选）", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
            Text(
                "输入图片中的 5 位字符，通过后可立即恢复抢答；也可以等待冷却结束。",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
            IdiomLocalChallenge(
                roomId = roomId,
                gameId = cooldown.gameId,
                challengeId = challengeId,
                chatRepository = chatRepository,
                verifying = verifying,
                onVerify = { answer -> onVerify(challengeId, answer) }
            )
        }
        if (!verificationHint.isNullOrBlank()) {
            Text(verificationHint, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Fixed-size, bounded local PNG, never HTML/SVG/external CAPTCHA. */
private suspend fun decodeIdiomChallenge(encoded: String): ImageBitmap? = withContext(Dispatchers.Default) {
    if (encoded.isBlank() || encoded.length > 150_000 ||
        encoded.any { it !in 'A'..'Z' && it !in 'a'..'z' && it !in '0'..'9' && it != '+' && it != '/' && it != '=' }) return@withContext null
    try {
        val bytes = Base64.decode(encoded, Base64.DEFAULT)
        // The endpoint returns a 230x72 PNG. Reject arbitrary image formats/dimensions
        // before allocating a bitmap.
        if (bytes.size < 24 || (bytes[0].toInt() and 0xff) != 137 ||
            bytes[1] != 80.toByte() || bytes[2] != 78.toByte() || bytes[3] != 71.toByte()) return@withContext null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth != 230 || bounds.outHeight != 72 || bounds.outMimeType != "image/png") return@withContext null
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: IllegalArgumentException) {
        null
    }
}

@Composable
private fun IdiomLocalChallenge(
    roomId: String,
    gameId: String,
    challengeId: String,
    chatRepository: ChatRepository,
    verifying: Boolean,
    onVerify: (String) -> Unit
) {
    var image by remember(roomId, gameId, challengeId) { mutableStateOf<ImageBitmap?>(null) }
    var answer by remember(roomId, gameId, challengeId) { mutableStateOf("") }
    var retry by remember(roomId, gameId, challengeId) { mutableStateOf(0) }
    var failed by remember(roomId, gameId, challengeId) { mutableStateOf(false) }
    LaunchedEffect(roomId, gameId, challengeId, retry) {
        failed = false
        image = null
        chatRepository.getIdiomChallenge(roomId, gameId, challengeId).collect { result ->
            when (result) {
                is Resource.Success -> {
                    image = decodeIdiomChallenge(result.data.imageBase64)
                    failed = image == null
                }
                is Resource.Error -> failed = true
                Resource.Loading -> Unit
            }
        }
    }
    val ready = image != null && answer.length == 5 && !verifying
    fun submit() {
        if (ready) onVerify(answer)
    }
    // Keep the image slot fixed during loading or retries.
    Box(
        modifier = Modifier
            .widthIn(max = 230.dp)
            .fillMaxWidth()
            .height(72.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        val loaded = image
        when {
            loaded != null -> Image(
                bitmap = loaded,
                contentDescription = "接龙图形验证码",
                modifier = Modifier.fillMaxWidth().height(72.dp),
                contentScale = ContentScale.Fit
            )
            failed -> TextButton(onClick = { retry += 1 }, enabled = !verifying) { Text("图片暂不可用，点此重试") }
            else -> GlassWaitingMark(strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
        }
    }
    OutlinedTextField(
        value = answer,
        onValueChange = { answer = normalizeIdiomChallengeAnswer(it) },
        enabled = !verifying,
        singleLine = true,
        label = { Text("图形验证码") },
        placeholder = { Text("5 位字符") },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = { submit() }),
        modifier = Modifier.fillMaxWidth()
    )
    DeepButton(
        text = if (verifying) "验证中" else "立即恢复",
        onClick = { submit() },
        enabled = ready,
        isLoading = verifying,
        height = 40.dp
    )
}
