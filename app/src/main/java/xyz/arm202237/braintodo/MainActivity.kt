package xyz.arm202237.braintodo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                var baseUrl by remember { mutableStateOf(TokenStore.getBaseUrl(this)) }
                var token by remember { mutableStateOf(TokenStore.getToken(this)) }
                var status by remember { mutableStateOf("等待同步") }
                val scope = rememberCoroutineScope()

                // 前台打开时每分钟轮询一次，自动刷新桌面小组件
                LaunchedEffect(Unit) {
                    while (true) {
                        runCatching {
                            TodoApi.fetchAndCacheTasks(applicationContext).onSuccess {
                                status = "已同步 ${it.size} 条任务"
                                TodoWidget().updateAll(applicationContext)
                            }
                            TodoApi.listenSseEvents(applicationContext) {
                                status = "已自动刷新"
                                TodoWidget().updateAll(applicationContext)
                            }
                        }.onFailure {
                            status = "连接中断: ${it.message}，5秒后重连"
                        }
                        delay(5000)
                    }
                }

                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Brain Todo 小组件配置", style = MaterialTheme.typography.headlineSmall)
                        Text("状态：$status", style = MaterialTheme.typography.bodyMedium)

                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            label = { Text("API 根地址") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = token,
                            onValueChange = { token = it },
                            label = { Text("auth-gate 设备令牌 (Bearer Token)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = {
                                TokenStore.saveBaseUrl(applicationContext, baseUrl)
                                TokenStore.saveToken(applicationContext, token)
                                scope.launch {
                                    status = "正在验证并同步..."
                                    val res = TodoApi.fetchAndCacheTasks(applicationContext)
                                    if (res.isSuccess) {
                                        TodoWidget().updateAll(applicationContext)
                                        status = "保存成功，已拉取 ${res.getOrNull()?.size ?: 0} 条待办"
                                    } else {
                                        status = "同步失败: ${res.exceptionOrNull()?.message}"
                                    }
                                }
                            }) {
                                Text("保存并同步")
                            }

                            OutlinedButton(onClick = {
                                scope.launch {
                                    TodoApi.fetchAndCacheTasks(applicationContext)
                                    TodoWidget().updateAll(applicationContext)
                                    status = "已手动刷新小组件"
                                }
                            }) {
                                Text("刷新小组件")
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "使用说明：先在 https://calendar.arm.202237.xyz/auth/device-todo/setup 生成设备令牌，填到这里保存后，在 Pixel 桌面长按 → 小组件 → 添加「Brain Todo」即可桌面一键勾选和新建。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}