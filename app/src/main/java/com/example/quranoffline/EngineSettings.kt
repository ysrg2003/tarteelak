package com.example.quranoffline

import ai.quranlab.tajweedformer.compose.SharingSettings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.quranoffline.data.CorrectionSettings
import com.example.quranoffline.data.RecitationEngine
import com.example.quranoffline.data.quranlab.ModelManager
import com.example.quranoffline.data.quranlab.ModelState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun EngineCard(settings: CorrectionSettings, onUpdate: ((CorrectionSettings) -> CorrectionSettings) -> Unit) {
    val model by ModelManager.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = settings.engine
    fun download(allowMetered: Boolean) { scope.launch(Dispatchers.IO) { ModelManager.prepare(context, allowMetered) } }
    val onDownload: (Boolean) -> Unit = ::download
    val onDelete: () -> Unit = { scope.launch(Dispatchers.IO) { ModelManager.remove(context) } }
    val onSelect: (RecitationEngine) -> Unit = { chosen ->
        onUpdate { it.copy(engine = chosen) }
        if (chosen == RecitationEngine.QURANLAB_ON_DEVICE) download(false)
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("محرّك التسميع", style = MaterialTheme.typography.titleMedium)
            listOf(
                RecitationEngine.QURANLAB_ON_DEVICE to "على الجهاز (بدون إنترنت بعد التنزيل)",
                RecitationEngine.SYSTEM_SPEECH to "التعرّف الصوتي للنظام",
            ).forEach { (value, label) ->
                Row(Modifier.fillMaxWidth().clickable { onSelect(value) }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = engine == value, onClick = { onSelect(value) })
                    Text(label)
                }
            }
            if (engine == RecitationEngine.QURANLAB_ON_DEVICE) Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = settings.onDeviceCorrection,
                    onCheckedChange = { on -> onUpdate { it.copy(onDeviceCorrection = on) } },
                )
                Text("تصحيح الأخطاء (تجريبي: قد يخطئ ولا يغني عن معلّم)")
            }
            if (engine == RecitationEngine.QURANLAB_ON_DEVICE) when (val s = model) {
                is ModelState.Ready -> {
                    OutlinedButton(onClick = onDelete) { Text("حذف النموذج") }
                    // The SDK requires the learner to be able to see and change the sharing choice.
                    ModelManager.client(context)?.let { SharingSettings(it) }
                }
                is ModelState.Downloading ->
                    LinearProgressIndicator(progress = { if (s.total > 0) s.done.toFloat() / s.total else 0f }, modifier = Modifier.fillMaxWidth())
                ModelState.AwaitingConsent -> Button(onClick = { onDownload(true) }) { Text("تنزيل 56 MB ببيانات الهاتف") }
                ModelState.Unsupported -> Text("لا يوجد مفتاح Quran Lab صالح في هذه النسخة (يبدأ بـ qlk_)")
                is ModelState.Failed -> {
                    Text("تعذّر تجهيز النموذج (${s.code})")
                    Button(onClick = { onDownload(false) }) { Text("إعادة المحاولة") }
                }
                ModelState.Absent -> Button(onClick = { onDownload(false) }) { Text("تنزيل النموذج") }
            }
        }
    }
}
