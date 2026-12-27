package xyz.arm202237.braintodo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.launch

class QuickAddActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                var title by remember { mutableStateOf("") }
                var submitting by remember { mutableStateOf(false) }
                var errorMsg by remember { mutableStateOf<String?>(null) }
                val scope = rememberCoroutineScope()

                Surface(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("快速新建待办", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            placeholder = { Text("输入待办内容...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (errorMsg != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { finish() }) { Text("取消") }
                            Button(
                                enabled = title.isNotBlank() && !submitting,
                                onClick = {
                                    submitting = true
                                    errorMsg = null
                                    scope.launch {
                                        val result = TodoApi.createTask(applicationContext, title)
                                        if (result.isSuccess) {
                                            TodoWidget().updateAll(applicationContext)
                                            finish()
                                        } else {
                                            errorMsg = "提交失败: ${result.exceptionOrNull()?.message}"
                                            submitting = false
                                        }
                                    }
                                }
                            ) {
                                Text(if (submitting) "保存中..." else "添加")
                            }
                        }
                    }
                }
            }
        }
    }
}