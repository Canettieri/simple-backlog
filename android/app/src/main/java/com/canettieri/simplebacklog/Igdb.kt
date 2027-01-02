package com.canettieri.simplebacklog

import android.content.Context
import android.util.Base64
import org.bouncycastle.crypto.generators.SCrypt
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneOffset
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

internal data class IgdbCredentials(val clientId:String,val clientSecret:String){
    init{
        require(clientId.matches(Regex("[A-Za-z0-9_-]{8,128}"))&&clientSecret.matches(Regex("[A-Za-z0-9_-]{8,256}"))){"Client ID ou Client Secret inválido."}
    }
    fun json()=JSONObject().put("clientId",clientId).put("clientSecret",clientSecret)
    override fun toString()="IgdbCredentials(redacted)"
    companion object{fun from(j:JSONObject)=IgdbCredentials(j.getString("clientId"),j.getString("clientSecret"))}
}

internal fun readCredentialEnvelope(input:InputStream):JSONObject{
    DataInputStream(input.buffered()).use{data->
        val magic=ByteArray(8);data.readFully(magic)
        require(magic.contentEquals("SLBKP1\r\n".toByteArray(Charsets.US_ASCII))){"Arquivo de backup inválido."}
        val n=data.readInt();require(n in 1..4*1024*1024){"Manifesto inválido."}
        val bytes=ByteArray(n);data.readFully(bytes)
        val manifest=JSONObject(bytes.toString(Charsets.UTF_8))
        require(manifest.optInt("format")==1&&manifest.optString("mode")=="real"){"Backup incompatível."}
        return manifest.optJSONObject("credentials")?:error("Este backup não contém credenciais IGDB. Ative a inclusão de credenciais no backup do PC.")
    }
}
internal fun unlockIgdb(envelope:JSONObject,password:String):IgdbCredentials{
    require(password.length in 12..256){"Informe a senha do backup (12 a 256 caracteres)."}
    fun decode(name:String,min:Int,max:Int=min):ByteArray {
        val s=envelope.getString(name);require(s.length<=((max+2)/3)*4)
        return Base64.decode(s,Base64.NO_WRAP).also{require(it.size in min..max&&Base64.encodeToString(it,Base64.NO_WRAP)==s)}
    }
    val pwd=password.toByteArray(Charsets.UTF_8)
    var key:ByteArray?=null
    try{
        require(envelope.optInt("version")==1)
        val salt=decode("salt",16);val nonce=decode("nonce",12);val tag=decode("tag",16);val ct=decode("ciphertext",1,1024)
        key=SCrypt.generate(pwd,salt,32768,8,1,32)
        val c=Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,nonce))
        c.updateAAD("Simple Backlog API credentials v1".toByteArray(Charsets.UTF_8))
        val plain=c.doFinal(ct+tag)
        try{return IgdbCredentials.from(JSONObject(plain.toString(Charsets.UTF_8)))}finally{plain.fill(0)}
    }catch(_:Exception){error("Senha incorreta ou credenciais criptografadas inválidas.")}
    finally{pwd.fill(0);key?.fill(0)}
}

private const val FIELDS="name,first_release_date,cover.image_id,platforms.name,genres.name,game_type.type,summary,storyline,dlcs.id,dlcs.name,expansions.id,expansions.name"
internal class Igdb(context:Context){
    private val vault=TokenVault(context,"simple-backlog-igdb","igdb_auth")
    private val covers=File(context.filesDir,"catalog-covers").apply{mkdirs()}
    private var credentials:IgdbCredentials?=vault.load()?.let{runCatching{IgdbCredentials.from(JSONObject(it))}.getOrNull()}
    private var token:String?=null
    private var expires=0L
    val configured get()=credentials!=null
    private fun connect(url:String)=(URL(url).openConnection() as HttpURLConnection).apply{
        connectTimeout=16000;readTimeout=16000;instanceFollowRedirects=false
    }
    private fun read(input:InputStream,max:Int):ByteArray=input.use{
        val out=java.io.ByteArrayOutputStream();val b=ByteArray(8192)
        while(true){val n=it.read(b);if(n<0)break;check(out.size()+n<=max){"Resposta da IGDB muito grande."};out.write(b,0,n)}
        out.toByteArray()
    }
    private fun access(c:IgdbCredentials):String{
        if(expires>System.currentTimeMillis()+60000)token?.let{return it}
        val conn=connect("https://id.twitch.tv/oauth2/token")
        try{
            conn.requestMethod="POST";conn.doOutput=true
            conn.setRequestProperty("Content-Type","application/x-www-form-urlencoded")
            fun e(x:String)=URLEncoder.encode(x,"UTF-8")
            conn.outputStream.use{it.write(("client_id="+e(c.clientId)+"&client_secret="+e(c.clientSecret)+"&grant_type=client_credentials").toByteArray())}
            check(conn.responseCode in 200..299){"Credenciais IGDB recusadas. Confira o Client ID e o Client Secret."}
            val j=JSONObject(read(conn.inputStream,1000000).toString(Charsets.UTF_8))
            val t=j.getString("access_token");check(t.isNotBlank()&&j.optString("token_type").equals("bearer",true))
            token=t;expires=System.currentTimeMillis()+j.getLong("expires_in").coerceIn(1,5184000)*1000
            return t
        }finally{conn.disconnect()}
    }
    private fun query(c:IgdbCredentials,body:String):JSONArray{
        repeat(2){attempt->
            val conn=connect("https://api.igdb.com/v4/games")
            try{
                conn.requestMethod="POST";conn.doOutput=true
                conn.setRequestProperty("Client-ID",c.clientId);conn.setRequestProperty("Authorization","Bearer "+access(c))
                conn.setRequestProperty("Content-Type","text/plain");conn.setRequestProperty("Accept","application/json")
                conn.outputStream.use{it.write(body.toByteArray(Charsets.UTF_8))}
                val status=conn.responseCode
                if(status==401&&attempt==0){token=null;expires=0;return@repeat}
                check(status!=429){"Limite de pesquisas da IGDB. Aguarde um momento."}
                check(status !in listOf(401,403)){"Credenciais IGDB recusadas."}
                check(status in 200..299){"Não foi possível consultar a IGDB agora."}
                return JSONArray(read(conn.inputStream,4000000).toString(Charsets.UTF_8))
            }finally{conn.disconnect()}
        }
        error("Não foi possível autenticar na IGDB.")
    }
    @Synchronized fun configure(c:IgdbCredentials){
        val old=credentials;token=null;expires=0
        try{query(c,"fields id; limit 1;");vault.save(c.json().toString());credentials=c}
        catch(e:Exception){credentials=old;token=null;expires=0;throw e}
    }
    @Synchronized fun clear(){vault.clear();credentials=null;token=null;expires=0}
    private fun parse(j:JSONObject):CatalogGame?{
        val id=j.optLong("id");val name=j.optString("name").trim().take(300)
        if(id<=0||name.isBlank()||Regex("^(dlc|downloadable content|expansion|update)\\b",RegexOption.IGNORE_CASE).containsMatchIn(j.optJSONObject("game_type")?.optString("type").orEmpty()))return null
        fun names(k:String)=j.optJSONArray(k)?.let{a->(0 until a.length()).mapNotNull{a.optJSONObject(it)?.optString("name")?.trim()?.take(240)?.takeIf(String::isNotBlank)}.distinct()}.orEmpty()
        val year=if(j.has("first_release_date"))runCatching{Instant.ofEpochSecond(j.getLong("first_release_date")).atZone(ZoneOffset.UTC).year.toString()}.getOrDefault("") else ""
        val cover=j.optJSONObject("cover")?.optString("image_id")?.takeIf{it.matches(Regex("[A-Za-z0-9_-]{1,80}"))}.orEmpty()
        val dlcs=(names("dlcs")+names("expansions")).distinct()
        return CatalogGame(id,name,year,names("platforms"),cover,names("genres"),j.optString("summary").ifBlank{j.optString("storyline")}.take(250000),dlcs)
    }
    @Synchronized fun search(text:String):List<CatalogGame>{
        val c=credentials?:error("Configure a IGDB primeiro.")
        val clean=text.map{if(it=='"'||it=='\\'||it==';'||it.code<32||it.code==127)' ' else it}.joinToString("").trim().take(120)
        if(clean.length<3)return emptyList()
        val a=query(c,"search \"$clean\"; fields $FIELDS; limit 40;")
        return (0 until a.length()).mapNotNull{a.optJSONObject(it)?.let(::parse)}.distinctBy{it.id}
    }
    @Synchronized fun details(g:CatalogGame):CatalogGame{
        val c=credentials?:error("Configure a IGDB primeiro.")
        val a=query(c,"fields $FIELDS; where id = ${g.id}; limit 1;")
        val full=a.optJSONObject(0)?.let(::parse)?.takeIf{it.id==g.id}?:error("Jogo não encontrado na IGDB.")
        if(full.coverId.isNotBlank()){
            val target=File(covers,full.coverId+".jpg")
            if(!target.isFile){
                val conn=connect("https://images.igdb.com/igdb/image/upload/t_cover_big/${full.coverId}.jpg")
                try{
                    if(conn.responseCode in 200..299){
                        val bytes=read(conn.inputStream,8000000)
                        if(bytes.size>=3&&bytes[0]==0xff.toByte()&&bytes[1]==0xd8.toByte()&&bytes[2]==0xff.toByte()){
                            val temp=File(covers,full.coverId+".tmp");try{temp.writeBytes(bytes);check(temp.renameTo(target))}finally{temp.delete()}
                        }
                    }
                }catch(_:Exception){}finally{conn.disconnect()}
            }
        }
        return full
    }
}
