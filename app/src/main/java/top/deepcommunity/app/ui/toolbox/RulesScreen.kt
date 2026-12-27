package top.deepcommunity.app.ui.toolbox

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import top.deepcommunity.app.core.designsystem.component.featheredVerticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.designsystem.component.DeepButton
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.component.MarkdownContent
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.CommunityRulesDto
import top.deepcommunity.app.data.model.SiteContentDto

/**
 * 原生社区规范与免责声明页面
 */
@Composable
fun RulesScreen(
    onBackClick: () -> Unit,
    initialTab: Int = 0,
    viewModel: ToolboxViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = viewModel.communityRepo

    var selectedTab by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(initialTab) }
    var rules by remember { mutableStateOf<CommunityRulesDto?>(null) }
    var legal by remember { mutableStateOf<SiteContentDto?>(null) }
    var loadError by remember(selectedTab) { mutableStateOf<String?>(null) }
    var refresh by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var isLoading by remember(selectedTab) { mutableStateOf(true) }
    var isEndorsing by remember { mutableStateOf(false) }

    fun loadData() { refresh++ }
    LaunchedEffect(selectedTab, refresh) {
        loadError = null
        val cached = if (selectedTab == 0) rules != null else legal != null
        fun failed(message: String) {
            if (cached) android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
            else loadError = message
        }
        isLoading = true
        if (selectedTab == 0) {
            repo.getCommunityRules().collect { res ->
                if (res !is Resource.Loading) isLoading = false
                if (res is Resource.Error) failed(res.message)
                if (res is Resource.Success) rules = res.data
            }
        } else {
            repo.getLegalDisclaimer().collect { res ->
                if (res !is Resource.Loading) isLoading = false
                if (res is Resource.Error) failed(res.message)
                if (res is Resource.Success) legal = res.data
            }
        }
    }

    ToolboxPageScaffold(
        title = if (selectedTab == 0) "社区自治公约" else "免责与法律声明",
        subtitle = if (selectedTab == 0 && rules != null) "${rules?.version} · 已有 ${rules?.endorsementsCount} 位极客签署" else "DeepCommunity",
        onBackClick = onBackClick,
        onRefreshClick = { loadData() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            ToolboxSegmentedTabs(
                tabs = listOf("社区规范", "免责声明"),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it }
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (isLoading) {
                ToolboxLoadingBox()
            } else if (loadError != null) {
                ToolboxLoadError(loadError.orEmpty()) { loadData() }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .featheredVerticalScroll(rememberScrollState())
                ) {
                    if (selectedTab == 0) {
                        val r = rules
                        if (r == null) {
                            ToolboxEmptyBox("暂未获取到社区规范内容")
                        } else {
                            GlassBox(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = r.title,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    MarkdownContent(markdown = r.content)
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            DeepButton(
                                text = if (r.userEndorsed) "已签署承诺恪守公约（点击撤销）" else "我已阅读并签署承诺恪守公约",
                                isPrimary = !r.userEndorsed,
                                isLoading = isEndorsing,
                                onClick = {
                                    scope.launch {
                                        isEndorsing = true
                                        repo.endorseRules(r.userEndorsed).collect { res ->
                                            if (res !is Resource.Loading) isEndorsing = false
                                            when (res) {
                                                is Resource.Success -> {
                                                    rules = r.copy(
                                                        userEndorsed = res.data.userEndorsed,
                                                        endorsementsCount = res.data.endorsementsCount
                                                    )
                                                    Toast.makeText(
                                                        context,
                                                        if (res.data.userEndorsed) "已签署社区公约" else "已撤销签署",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                                is Resource.Error -> Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                                else -> Unit
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    } else {
                        val l = legal
                        if (l == null || l.content.isBlank()) {
                            ToolboxEmptyBox("暂无免责声明内容")
                        } else {
                            GlassBox(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = l.title.ifBlank { "免责与法律声明" },
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    MarkdownContent(markdown = l.content)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(28.dp))
                }
            }
        }
    }
}
