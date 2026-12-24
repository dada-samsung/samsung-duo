package com.jake.duolauncher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable
internal fun LayoutRestorePreview(preview: LayoutImportPreview, onRestore: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(onDismissRequest = onCancel, modifier = Modifier.testTag("layout-restore-preview"),
        title = { Text("预览已恢复的布局") }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${preview.appCount} 个应用 · ${preview.folderCount} 个文件夹 · ${preview.widgetCount} 个小组件")
                if (preview.layout.leadingSlots.any { it != null } || preview.layout.widgetPlacements.any { it.page == -1 })
                    Text("包含你的展开专属页。", style = MaterialTheme.typography.bodySmall)
                Text("同时还会恢复图标布局、标签、搜索和状态设置。")
                Text("您所选的桌面背景照片不会包含在布局备份中。",
                    style = MaterialTheme.typography.bodySmall)
                if (preview.missingApps.isNotEmpty()) {
                    Text("不可用的应用（${preview.missingApps.size}）", style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.error)
                    preview.missingApps.forEach { saved ->
                        val label = saved.substringAfterLast('(').removeSuffix(")").takeIf { it.isNotBlank() } ?: "不可用的应用"
                        Text("• $label — 其已保存的位置将保持空白")
                    }
                }
                if (preview.profileIssues.isNotEmpty()) {
                    Text("配置文件提醒", style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.error)
                    preview.profileIssues.forEach { Text("• $it") }
                }
                val reconnect = preview.layout.widgetPlacements.count { it.id == NEEDS_BINDING_WIDGET }
                if (reconnect > 0) Text("$reconnect 个小组件${if (reconnect == 1) "" else "s"} will keep their saved space and ask to reconnect after restore.")
                Text("在您选择“恢复”前，不会进行任何更改。", style = MaterialTheme.typography.bodySmall)
            }
        }, confirmButton = { Button(onClick = onRestore, modifier = Modifier.testTag("layout-restore-apply")) { Text("恢复") } },
        dismissButton = { TextButton(onClick = onCancel, modifier = Modifier.testTag("layout-restore-cancel")) { Text("取消") } })
}
