package com.hamoudahide.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HamoudaApp(getSharedPreferences("hamouda_hide", MODE_PRIVATE)) }
    }
}

@Composable
fun HamoudaApp(prefs: android.content.SharedPreferences) {
    var baseUrl by remember { mutableStateOf(prefs.getString("base_url", "https://YOUR-DOMAIN.example") ?: "") }
    var token by remember { mutableStateOf(prefs.getString("device_token", "") ?: "") }
    var deviceId by remember { mutableStateOf(prefs.getString("device_id", "") ?: "") }
    var code by remember { mutableStateOf("") }; var joinCode by remember { mutableStateOf("") }
    var requestId by remember { mutableStateOf("") }; var message by remember { mutableStateOf("") }
    var chat by remember { mutableStateOf("") }; var status by remember { mutableStateOf("أدخل رابط الخادم ثم سجّل هذا الهاتف.") }
    var busy by remember { mutableStateOf(false) }; val scope = rememberCoroutineScope()
    fun runTask(block: suspend () -> String) {
        if (busy) return
        scope.launch { busy = true; status = try { withContext(Dispatchers.IO) { block() } } catch (e: Exception) { "حدث خطأ: ${e.message}" }; busy = false }
    }
    MaterialTheme(colorScheme = darkColorScheme()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("HAMOUDA HIDE", style = MaterialTheme.typography.headlineMedium)
            Text("ربط آمن بموافقة الطرفين", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(baseUrl, { baseUrl = it.trim(); prefs.edit().putString("base_url", baseUrl).apply() }, label = { Text("رابط API (HTTPS)") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = { runTask {
                require(baseUrl.startsWith("https://")) { "استخدم رابط HTTPS آمن للخادم." }
                val id = deviceId.ifBlank { java.util.UUID.randomUUID().toString() }
                val result = Api.post(baseUrl, "/v1/register", null, JSONObject().put("deviceId", id))
                val newToken = result.getString("token"); deviceId = id; token = newToken
                prefs.edit().putString("device_id", id).putString("device_token", newToken).apply()
                "تم تسجيل الهاتف."
            } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("تسجيل هذا الهاتف") }
            HorizontalDivider()
            Text("إنشاء طلب ربط", style = MaterialTheme.typography.titleLarge)
            Button(onClick = { runTask { val r = Api.post(baseUrl, "/v1/pairing/create", token, JSONObject()); code = r.getString("code"); "تم إنشاء كود مؤقت صالح لخمس دقائق." } }, enabled = token.isNotBlank() && !busy, modifier = Modifier.fillMaxWidth()) { Text("إنشاء كود ربط") }
            if (code.isNotBlank()) Text("كود الربط: $code", style = MaterialTheme.typography.headlineSmall)
            HorizontalDivider()
            Text("طلب الربط بهاتف آخر", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(joinCode, { joinCode = it.filter(Char::isDigit).take(6) }, label = { Text("أدخل كود الربط") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = { runTask { Api.post(baseUrl, "/v1/pairing/request", token, JSONObject().put("code", joinCode)); "تم إرسال الطلب. ينتظر موافقة الهاتف الأول." } }, enabled = token.isNotBlank() && joinCode.length == 6 && !busy, modifier = Modifier.fillMaxWidth()) { Text("إرسال طلب الربط") }
            HorizontalDivider()
            Text("طلبات الربط الواردة", style = MaterialTheme.typography.titleLarge)
            Button(onClick = { runTask {
                val arr = Api.get(baseUrl, "/v1/pairing/requests", token).getJSONArray("requests")
                if (arr.length() == 0) "لا توجد طلبات معلّقة." else { requestId = arr.getJSONObject(0).getString("requestId"); "يوجد طلب ربط جديد. راجعه قبل الموافقة." }
            } }, enabled = token.isNotBlank() && !busy, modifier = Modifier.fillMaxWidth()) { Text("تحديث الطلبات") }
            if (requestId.isNotBlank()) Button(onClick = { runTask { Api.post(baseUrl, "/v1/pairing/accept", token, JSONObject().put("requestId", requestId)); requestId = ""; "تمت الموافقة والربط." } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("أوافق على ربط هذا الجهاز") }
            HorizontalDivider()
            Text("الرسائل بين الجهازين", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(message, { message = it }, label = { Text("اكتب رسالة") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = { runTask { require(message.isNotBlank()) { "اكتب رسالة أولاً." }; Api.post(baseUrl, "/v1/messages", token, JSONObject().put("text", message)); message = ""; "تم إرسال الرسالة." } }, enabled = token.isNotBlank() && message.isNotBlank() && !busy, modifier = Modifier.fillMaxWidth()) { Text("إرسال") }
            Button(onClick = { runTask {
                val arr = Api.get(baseUrl, "/v1/messages", token).getJSONArray("messages")
                chat = (0 until arr.length()).joinToString("\n") { i -> val m = arr.getJSONObject(i); "${m.optString("from", "جهاز")}: ${m.optString("text")}" }
                if (chat.isBlank()) "لا توجد رسائل بعد." else "تم تحديث الرسائل."
            } }, enabled = token.isNotBlank() && !busy, modifier = Modifier.fillMaxWidth()) { Text("تحديث الرسائل") }
            if (chat.isNotBlank()) Text(chat)
            Button(onClick = { runTask { Api.post(baseUrl, "/v1/pairing/revoke", token, JSONObject()); code = ""; chat = ""; "تم إلغاء الربط بين الجهازين." } }, enabled = token.isNotBlank() && !busy, modifier = Modifier.fillMaxWidth()) { Text("إلغاء الربط") }
            HorizontalDivider()
            Text("الحالة: $status")
            Text("نسخة أولية: الخادم التجريبي لا يحتفظ بالبيانات بعد إعادة التشغيل، والرسائل ليست مشفّرة من طرف إلى طرف.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

object Api {
    fun post(base: String, path: String, token: String?, body: JSONObject): JSONObject = request(base, path, token, "POST", body)
    fun get(base: String, path: String, token: String?): JSONObject = request(base, path, token, "GET", null)
    private fun request(base: String, path: String, token: String?, method: String, body: JSONObject?): JSONObject {
        val root = base.trimEnd('/'); require(root.startsWith("https://")) { "يجب استخدام HTTPS." }
        val c = (URL(root + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method; connectTimeout = 10000; readTimeout = 10000
            setRequestProperty("Accept", "application/json"); if (token != null) setRequestProperty("Authorization", "Bearer $token")
            if (body != null) { doOutput = true; setRequestProperty("Content-Type", "application/json") }
        }
        if (body != null) c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val stream = if (c.responseCode in 200..299) c.inputStream else c.errorStream
        val response = stream.bufferedReader().use { it.readText() }
        if (c.responseCode !in 200..299) throw IllegalStateException(JSONObject(response).optString("error", "HTTP ${c.responseCode}"))
        c.disconnect(); return JSONObject(response)
    }
}
