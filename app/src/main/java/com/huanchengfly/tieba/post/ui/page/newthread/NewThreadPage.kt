package com.huanchengfly.tieba.post.ui.page.newthread

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.github.panpf.sketch.compose.AsyncImage
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.api.TiebaApi
import com.huanchengfly.tieba.post.arch.GlobalEvent
import com.huanchengfly.tieba.post.arch.GlobalEventFlow
import com.huanchengfly.tieba.post.arch.emitGlobalEvent
import com.huanchengfly.tieba.post.components.ImageUploader
import com.huanchengfly.tieba.post.toastShort
import com.huanchengfly.tieba.post.ui.common.theme.compose.ExtendedTheme
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon
import com.huanchengfly.tieba.post.ui.widgets.compose.BaseTextField
import com.huanchengfly.tieba.post.ui.widgets.compose.MyScaffold
import com.huanchengfly.tieba.post.ui.widgets.compose.Toolbar
import com.huanchengfly.tieba.post.utils.FileUtil
import com.huanchengfly.tieba.post.utils.PickMediasRequest
import com.huanchengfly.tieba.post.App
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * 发表主题帖页面
 *
 * 由吧页面悬浮按钮（forumFabFunction = "post"）进入，
 * 走老客户端 c/c/thread/add 端点。
 *
 * 支持附带图片：本地选图 → /c/s/uploadPicture 上传 →
 * 正文尾部以 #(pic,picId,宽,高) 标记随 content 提交，服务端展开成图。
 */
@Composable
fun NewThreadPage(
    forumName: String,
    forumId: String,
    navigator: NavHostController? = null,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var title by rememberSaveable { mutableStateOf("") }
    var content by rememberSaveable { mutableStateOf("") }
    var posting by remember { mutableStateOf(false) }
    val imageUris = remember { mutableStateListOf<String>() }
    // 选图请求 id：全局事件按 id 路由，避免和其他页面的选图器串线
    val pickRequestId = remember { UUID.randomUUID().toString() }

    LaunchedEffect(pickRequestId) {
        GlobalEventFlow
            .filterIsInstance<GlobalEvent.SelectedImages>()
            .collect {
                if (it.id == pickRequestId && it.images.isNotEmpty()) {
                    imageUris.addAll(it.images.map { uri -> uri.toString() })
                }
            }
    }

    val canPost = !posting && title.isNotBlank() && content.isNotBlank()

    fun submit() {
        if (!canPost) return
        posting = true
        coroutineScope.launch {
            var newTid: String? = null
            try {
                var finalContent = content
                if (imageUris.isNotEmpty()) {
                    val filePaths = imageUris.map {
                        FileUtil.getRealPathFromUri(App.INSTANCE, Uri.parse(it))
                    }
                    val results = ImageUploader(forumName)
                        .uploadImages(filePaths, false)
                        .first()
                    val failed = results.firstOrNull { it.errorCode != "0" }
                    if (failed != null) {
                        context.toastShort(
                            context.getString(
                                R.string.toast_post_failed,
                                failed.errorMsg.ifBlank { failed.errorCode }
                            )
                        )
                        return@launch
                    }
                    val imageContent = results.joinToString("\n") { pic ->
                        "#(pic,${pic.picId},${pic.picInfo.originPic.width},${pic.picInfo.originPic.height})"
                    }
                    finalContent = "$finalContent\n$imageContent"
                }
                val bean = TiebaApi.getInstance()
                    .addThread(
                        forumId = forumId,
                        forumName = forumName,
                        title = title,
                        content = finalContent
                    )
                    .first()
                if ((bean.errorCode == "0" || bean.no == "0") && bean.tid.isNotBlank()) {
                    newTid = bean.tid
                    context.toastShort(R.string.toast_post_success)
                } else {
                    val msg = bean.errorMsg.ifBlank {
                        bean.error.ifBlank { bean.msg.ifBlank { bean.errorCode } }
                    }
                    context.toastShort(context.getString(R.string.toast_post_failed, msg))
                }
            } catch (e: Exception) {
                context.toastShort(
                    context.getString(R.string.toast_post_failed, e.message ?: "unknown")
                )
            } finally {
                posting = false
            }
            if (newTid != null) {
                navigator?.popBackStack()
                navigator?.navigate("thread/$newTid")
            }
        }
    }

    MyScaffold(
        backgroundColor = androidx.compose.material.MaterialTheme.colors.surface,
        topBar = {
            Toolbar(
                title = {
                    Text(
                        text = stringResource(
                            id = R.string.title_new_thread,
                            forumName
                        )
                    )
                },
                navigationIcon = {
                    BackNavigationIcon(onBackPressed = { navigator?.popBackStack() })
                },
                actions = {
                    IconButton(
                        onClick = { submit() },
                        enabled = canPost
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(id = R.string.btn_send)
                        )
                    }
                }
            )
        }
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BaseTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier
                    .fillMaxWidth(),
                placeholder = {
                    Text(text = stringResource(id = R.string.new_thread_hint_title))
                },
                enabled = !posting,
                singleLine = true,
                maxLines = 1
            )
            BaseTextField(
                value = content,
                onValueChange = { content = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
                placeholder = {
                    Text(text = stringResource(id = R.string.new_thread_hint_content))
                },
                enabled = !posting
            )
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(imageUris) { index, imageUri ->
                    Box(
                        modifier = Modifier.size(88.dp)
                    ) {
                        AsyncImage(
                            imageUri = imageUri,
                            contentDescription = stringResource(id = R.string.desc_image),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .aspectRatio(1f)
                        )
                        IconButton(
                            onClick = { imageUris.removeAt(index) },
                            enabled = !posting,
                            modifier = Modifier.align(Alignment.TopEnd)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(id = R.string.desc_remove_image)
                            )
                        }
                    }
                }
                if (imageUris.size < 9) {
                    item {
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .aspectRatio(1f)
                                .background(ExtendedTheme.colors.chip)
                                .clickable(enabled = !posting) {
                                    coroutineScope.emitGlobalEvent(
                                        GlobalEvent.StartSelectImages(
                                            pickRequestId,
                                            9 - imageUris.size,
                                            PickMediasRequest.ImageOnly
                                        )
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(id = R.string.desc_add_image),
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
