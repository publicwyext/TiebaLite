package com.huanchengfly.tieba.post.ui.page.newthread

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.api.TiebaApi
import com.huanchengfly.tieba.post.toastShort
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon
import com.huanchengfly.tieba.post.ui.widgets.compose.BaseTextField
import com.huanchengfly.tieba.post.ui.widgets.compose.MyScaffold
import com.huanchengfly.tieba.post.ui.widgets.compose.Toolbar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 发表主题帖页面
 *
 * 由吧页面悬浮按钮（forumFabFunction = "post"）进入，
 * 走老客户端 c/c/thread/add 端点。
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

    val canPost = !posting && title.isNotBlank() && content.isNotBlank()

    fun submit() {
        if (!canPost) return
        posting = true
        coroutineScope.launch {
            var newTid: String? = null
            try {
                val bean = TiebaApi.getInstance()
                    .addThread(
                        forumId = forumId,
                        forumName = forumName,
                        title = title,
                        content = content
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
        }
    }
}
