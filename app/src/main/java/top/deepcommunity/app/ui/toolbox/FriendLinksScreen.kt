package top.deepcommunity.app.ui.toolbox

import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import androidx.compose.animation.core.tween
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.common.ThemeManager
import top.deepcommunity.app.core.designsystem.component.GlassBox
import top.deepcommunity.app.core.designsystem.theme.DeepTheme
import top.deepcommunity.app.data.model.FriendLinkDto

/**
 * 原生友链导航页面
 */
@Composable
fun FriendLinksScreen(
    onBackClick: () -> Unit,
    viewModel: ToolboxViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val repo = viewModel.communityRepo

    var links by remember { mutableStateOf<List<FriendLinkDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var showApplyDialog by remember { mutableStateOf(false) }

    fun loadLinks() {
        scope.launch {
            isLoading = true
            repo.getFriendLinks().collect { res ->
                if (res !is Resource.Loading) isLoading = false
                if (res is Resource.Success) links = res.data
            }
        }
    }

    LaunchedEffect(Unit) {
        loadLinks()
    }

    ToolboxPageScaffold(
        title = "友链导航",
        subtitle = "社区精选技术博客与极客站点",
        onBackClick = onBackClick,
        onRefreshClick = { loadLinks() },
        trailingAction = {
            GlassIconButton(onClick = { showApplyDialog = true }) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "申请友链",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    ) {
        if (isLoading) {
            ToolboxLoadingBox()
        } else if (links.isEmpty()) {
            ToolboxEmptyBox("暂无友情链接")
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(links, key = { it.id }) { link ->
                    GlassBox(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.animateItem(fadeInSpec = tween(140), fadeOutSpec = null, placementSpec = tween(190))
                            .fillMaxWidth()
                            .clickable {
                                ThemeManager.hapticIfEnabled(haptic)
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(link.url)).apply {
                                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                        }
                                    )
                                }.onFailure {
                                    Toast.makeText(context, "无法打开链接：${link.url}", Toast.LENGTH_SHORT).show()
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val iconUrl = link.iconUrl.takeIf { it.isNotBlank() && link.iconStatus != "failed" }?.let {
                                if (it.startsWith("http")) it else Constants.BASE_URL.trimEnd('/') + "/" + it.trimStart('/')
                            }
                            if (iconUrl != null) {
                                AsyncImage(
                                    model = iconUrl,
                                    contentDescription = link.siteName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(DeepTheme.extended.surfaceElevated)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                        .border(0.6.dp, DeepTheme.extended.border, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = link.siteName.take(1).uppercase(),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = link.siteName,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (link.description.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = link.description,
                                        fontSize = 12.sp,
                                        color = DeepTheme.extended.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Outlined.OpenInNew,
                                contentDescription = null,
                                tint = DeepTheme.extended.textTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showApplyDialog) {
        var siteName by remember { mutableStateOf("") }
        var siteUrl by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var contact by remember { mutableStateOf("") }
        var submitting by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!submitting) showApplyDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("申请友链互换", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = siteName,
                        onValueChange = { siteName = it },
                        label = { Text("站点名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = siteUrl,
                        onValueChange = { siteUrl = it },
                        label = { Text("站点 URL（https://...）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("站点简介（可选）") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = contact,
                        onValueChange = { contact = it },
                        label = { Text("联系方式（可选）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !submitting && siteName.isNotBlank() && siteUrl.trim().length >= 4,
                    onClick = {
                        scope.launch {
                            submitting = true
                            repo.applyFriendLink(siteName.trim(), siteUrl.trim(), desc.trim(), contact.trim()).collect { res ->
                                if (res !is Resource.Loading) submitting = false
                                when (res) {
                                    is Resource.Success -> {
                                        showApplyDialog = false
                                        Toast.makeText(context, "友链申请已提交，等待站长审核", Toast.LENGTH_SHORT).show()
                                    }
                                    is Resource.Error -> Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                    else -> Unit
                                }
                            }
                        }
                    }
                ) {
                    Text(if (submitting) "提交中…" else "提交申请")
                }
            },
            dismissButton = {
                TextButton(enabled = !submitting, onClick = { showApplyDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}
