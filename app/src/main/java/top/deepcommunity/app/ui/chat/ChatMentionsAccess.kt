package top.deepcommunity.app.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import top.deepcommunity.app.data.repository.ChatMentionsRepository

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ChatMentionsAccess {
    fun chatMentionsRepository(): ChatMentionsRepository
}

@Composable
internal fun rememberChatMentionsRepository(): ChatMentionsRepository {
    val app = LocalContext.current.applicationContext
    return remember(app) { EntryPointAccessors.fromApplication(app, ChatMentionsAccess::class.java).chatMentionsRepository() }
}
