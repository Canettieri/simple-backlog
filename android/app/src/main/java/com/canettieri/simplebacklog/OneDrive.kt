package com.canettieri.simplebacklog

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.coroutines.coroutineContext

private const val CLIENT_ID = "3f2c90e1-fb88-4a47-8287-6d407311f1f2"
private const val AUTH = "https://login.microsoftonline.com/consumers/oauth2/v2.0"
private const val GRAPH = "https://graph.microsoft.com/v1.0"
private const val SCOPE = "https://graph.microsoft.com/Files.ReadWrite.AppFolder offline_access"
private const val MAX_DOWNLOAD = 255_000_000L
private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

data class DeviceLogin(val code: String, val url: String, val deviceCode: String, val interval: Long, val expires: Long)
data class CloudBackup(val id: String, val name: String, val size: Long,val tag:String="")
private data class OAuthResult(val status: Int, val json: JSONObject)
internal class TokenVault(context: Context, private val alias:String="simple-backlog-onedrive", prefsName:String="cloud_auth") {
    private val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }
    fun load(): String? {
        val text = prefs.getString("refresh", null) ?: return null
        return try {
            val bytes = Base64.decode(text, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0,12)))
            cipher.doFinal(bytes.copyOfRange(12,bytes.size)).toString(Charsets.UTF_8)
        } catch (_: Exception) { clear(); null }
    }
    fun save(token: String) {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        check(prefs.edit().putString("refresh", Base64.encodeToString(c.iv + c.doFinal(token.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)).commit())
    }
    fun clear() { prefs.edit().remove("refresh").commit() }
}
class OneDrive(context: Context) {
    private val vault = TokenVault(context)
    private var refresh: String? = vault.load()
    private var access: String? = null
    private var expires = 0L
    val connected get() = refresh != null

    private fun connection(url: URL): HttpURLConnection {
        require(url.protocol == "https" && url.userInfo == null && (url.port == -1 || url.port == 443))
        return (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000; readTimeout = 30_000; instanceFollowRedirects = false
        }
    }
    private fun oauth(path: String, fields: Map<String,String>): OAuthResult {
        val c = connection(URL("$AUTH/$path"))
        try {
            c.requestMethod = "POST"; c.doOutput = true
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            val body = (fields + ("client_id" to CLIENT_ID)).entries.joinToString("&") { enc(it.key) + "=" + enc(it.value) }
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = c.responseCode
            val input = if (status in 200..299) c.inputStream else c.errorStream ?: error("Microsoft indisponível.")
            return OAuthResult(status, JSONObject(input.use { it.readLimited(1_000_000).toString(Charsets.UTF_8) }))
        } finally { c.disconnect() }
    }
    fun begin(): DeviceLogin {
        val result = oauth("devicecode", mapOf("scope" to SCOPE))
        check(result.status in 200..299) { "A Microsoft não aceitou a solicitação de acesso." }
        val j = result.json; val url = URL(j.getString("verification_uri"))
        require(url.protocol == "https" && url.host in listOf("www.microsoft.com", "microsoft.com") &&
            url.path.lowercase() in listOf("/link","/devicelogin") && url.query == null && url.userInfo == null && url.ref == null)
        val code = j.getString("user_code"); require(code.matches(Regex("[A-Za-z0-9-]{4,20}")))
        return DeviceLogin(code, url.toString(), j.getString("device_code"),
            j.optLong("interval",5).coerceIn(5,60), System.currentTimeMillis()+j.getLong("expires_in").coerceIn(1,3600)*1000)
    }
    suspend fun poll(login: DeviceLogin) {
        var interval = login.interval
        while(System.currentTimeMillis() < login.expires) {
            delay(interval*1000)
            coroutineContext.ensureActive()
            val result = oauth("token", mapOf("grant_type" to "urn:ietf:params:oauth:grant-type:device_code", "device_code" to login.deviceCode))
            if(result.status in 200..299) {
                coroutineContext.ensureActive()
                accept(result.json)
                return
            }
            when(result.json.optString("error")) {
                "authorization_pending" -> Unit
                "slow_down" -> interval = (interval+5).coerceAtMost(120)
                "authorization_declined", "access_denied" -> error("Autorização recusada.")
                "expired_token" -> error("O código expirou. Conecte novamente.")
                else -> error("Não foi possível concluir a autenticação.")
            }
        }
        error("O código expirou. Conecte novamente.")
    }
    private fun accept(j: JSONObject) {
        val fresh = j.optString("refresh_token").ifBlank { refresh ?: error("A Microsoft não concedeu acesso persistente.") }
        val token = j.getString("access_token")
        require(j.optString("token_type").equals("Bearer",true) && token.isNotBlank() && fresh.isNotBlank())
        vault.save(fresh); refresh = fresh; access = token
        expires = System.currentTimeMillis() + j.getLong("expires_in").coerceIn(1,86400)*1000
    }
    private fun token(): String {
        if (expires > System.currentTimeMillis()+60_000) access?.let { return it }
        val result = oauth("token",mapOf("grant_type" to "refresh_token","refresh_token" to (refresh ?: error("Conecte ao OneDrive.")),"scope" to SCOPE))
        if(result.status !in 200..299) {
            if(result.json.optString("error") in listOf("invalid_grant","interaction_required","invalid_client")) { disconnect(); error("Sua sessão expirou. Conecte novamente.") }
            error("Não foi possível renovar a conexão.")
        }
        accept(result.json); return access!!
    }
    fun disconnect() { vault.clear(); access=null; refresh=null; expires=0 }
    private fun graphJson(path: String): JSONObject {
        val u = URL(path)
        require(u.host == "graph.microsoft.com" && u.path.startsWith("/v1.0/"))
        val c = connection(u)
        try {
            c.setRequestProperty("Authorization","Bearer "+token())
            check(c.responseCode in 200..299) { "OneDrive indisponível ou acesso negado." }
            return JSONObject(c.inputStream.use { it.readLimited(8_000_000).toString(Charsets.UTF_8) })
        } finally { c.disconnect() }
    }
    fun latest(preferSync:Boolean=true): CloudBackup? {
        val appRoot = graphJson("$GRAPH/me/drive/special/approot").getString("id")
        var page: String? = "$GRAPH/me/drive/items/"+enc(appRoot)+"/children?%24select=id,name,size,file,eTag"
        var best: CloudBackup? = null; var sync:CloudBackup?=null
        val seen=mutableSetOf<String>()
        while(page != null) {
            check(seen.add(page) && seen.size <= 500) { "Muitos arquivos no OneDrive." }
            val j=graphJson(page)
            val entries=j.getJSONArray("value")
            for(i in 0 until entries.length()) {
                val item=entries.getJSONObject(i)
                val name=item.optString("name"); val size=item.optLong("size")
                if(item.optJSONObject("file")!=null && name.matches(Regex("slb-sync-[a-f0-9-]{36}\\.slbbackup")) && size in 1..MAX_DOWNLOAD){check(sync==null){"Mais de uma biblioteca de sincronização no OneDrive."};sync=CloudBackup(item.getString("id"),name,size,item.optString("eTag"))}
                if(item.optJSONObject("file") != null && name.matches(Regex("simple-backlog-cloud-[0-9]{8}T[0-9]{6}-[0-9]{3}Z-[a-f0-9]{16}\\.slbbackup")) && size in 1..MAX_DOWNLOAD) {
                    val candidate=CloudBackup(item.getString("id"),name,size,item.optString("eTag"))
                    if(best==null || candidate.name>best.name) best=candidate
                }
            }
            page=j.optString("@odata.nextLink").ifBlank { null }
        }
        return if(preferSync)sync?:best else best
    }
    fun uploadEdit(edit: PendingEdit) = uploadJson("slb-edit-${edit.libraryId}-${edit.id}.json",JSONObject(edit.json.toString()).apply{remove("local")})
    private fun uploadJson(name:String,json:JSONObject) {
        val folder=graphJson("$GRAPH/me/drive/special/approot").getString("id")

        val c=connection(URL("$GRAPH/me/drive/items/"+enc(folder)+":/"+enc(name)+":/content"))
        val bytes=json.toString().toByteArray(Charsets.UTF_8)
        require(bytes.size in 1..1_500_000)
        try {
            c.requestMethod="PUT";c.doOutput=true;c.setFixedLengthStreamingMode(bytes.size)
            c.setRequestProperty("Authorization","Bearer "+token())
            c.setRequestProperty("Content-Type","application/json")
            c.outputStream.use{it.write(bytes)}
            check(c.responseCode in 200..299){"Não foi possível enviar as alterações. Tentaremos novamente."}
            val result=JSONObject(c.inputStream.use{it.readLimited(1_000_000).toString(Charsets.UTF_8)})
            check(result.optString("name")==name&&result.optLong("size")==bytes.size.toLong())
        }finally{c.disconnect()}
    }
    suspend fun download(backup: CloudBackup, destination: File, progress: (Int)->Unit) {
        var url=URL("$GRAPH/me/drive/items/"+enc(backup.id)+"/content")
        repeat(6) { hop ->
            coroutineContext.ensureActive()
            val c=connection(url)
            try {
                if(hop==0) c.setRequestProperty("Authorization","Bearer "+token())
                val status=c.responseCode
                if(status in listOf(301,302,303,307,308)) {
                    url=URL(url,c.getHeaderField("Location") ?: error("Redirecionamento inválido."))
                } else {
                    check(status in 200..299) { "Não foi possível baixar o backup." }
                    c.inputStream.use { input -> destination.outputStream().use { out ->
                        val buf=ByteArray(128*1024); var total=0L
                        while(true) { coroutineContext.ensureActive(); val n=input.read(buf); if(n<0) break; total+=n
                            require(total<=backup.size && total<=MAX_DOWNLOAD) { "Tamanho do backup inválido." }
                            out.write(buf,0,n); progress((total*100/backup.size).toInt())
                        }
                        require(total==backup.size) { "Download incompleto." }
                    } }
                    return
                }
            } finally { c.disconnect() }
        }
        error("Redirecionamento inválido.")
    }
}
private fun java.io.InputStream.readLimited(limit:Int):ByteArray {
    val out=java.io.ByteArrayOutputStream(); val buffer=ByteArray(8192)
    while(true){val n=read(buffer);if(n<0)break;require(out.size()+n<=limit);out.write(buffer,0,n)}
    return out.toByteArray()
}
