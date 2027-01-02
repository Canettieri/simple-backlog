package com.canettieri.simplebacklog

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID

data class Completion(val date: String,val time: String,val platform: String)
data class Expansion(val name:String,val status:String)
data class Game(val id:Long,val name:String,val cover:File?,val year:String,val genres:List<String>,val platforms:List<String>,
    val statuses:List<String>,val rating:Double?,val hours:Double?,val favorite:Boolean,val complete:Boolean,val trashed:Boolean,
    val notes:String,val summary:String,val history:List<Completion>,val expansions:List<Expansion>,val availablePlatforms:List<String> = emptyList())
data class Library(val games:List<Game>,val createdAt:String,val credentialsIncluded:Boolean,val theme:String,val folder:File,val syncId:String?=null,val receipts:Map<String,String> = emptyMap())
private fun JSONArray.strings()=(0 until length()).map{getString(it)}
private fun Cursor.string(name:String)=getString(getColumnIndexOrThrow(name))?:""
private fun Cursor.number(name:String):Double?=getColumnIndexOrThrow(name).let{if(isNull(it))null else getDouble(it)}
private fun Cursor.flag(name:String)=getInt(getColumnIndexOrThrow(name))==1

class LibraryRepository(context:Context) {
    private val root=File(context.filesDir,"library").apply{mkdirs()}
    private val prefs=context.getSharedPreferences("library_snapshot",Context.MODE_PRIVATE)
    fun current():Library? {
        val id=prefs.getString("snapshot",null)?:return null
        if(!id.matches(Regex("snapshot-[a-f0-9-]{36}")))return null
        val dir=File(root,id)
        return readLibrary(dir,JSONObject(File(dir,"manifest.json").readText()))
    }
    fun importBackup(archive:File,expectedSyncId:String?=null):Library {
        require(archive.length() in 13L..255_000_000L){"Arquivo de backup muito grande ou inválido."}
        val stage=File(root,"snapshot-"+UUID.randomUUID()).apply{check(mkdir())}
        try {
            val manifest=extract(archive,stage)
            val library=readLibrary(stage,manifest)
            require(expectedSyncId==null||library.syncId==expectedSyncId){"Este backup pertence a outra biblioteca. As edições locais foram preservadas."}
            val old=prefs.getString("snapshot",null)
            check(prefs.edit().putString("snapshot",stage.name).commit()){"Não foi possível salvar a biblioteca local."}
            if(old!=null && old!=stage.name && old.matches(Regex("snapshot-[a-f0-9-]{36}"))) File(root,old).deleteRecursively()
            return library
        } catch(e:Exception) { stage.deleteRecursively();throw e }
    }
    private fun extract(archive:File,stage:File):JSONObject {
        DataInputStream(archive.inputStream().buffered()).use{ input ->
            val magic=ByteArray(8);input.readFully(magic)
            require(magic.contentEquals("SLBKP1\r\n".toByteArray(Charsets.US_ASCII))){"Este não é um backup do Simple Backlog."}
            val length=input.readInt();require(length in 1..4*1024*1024){"Manifesto inválido."}
            val buf=ByteArray(length);input.readFully(buf)
            val m=JSONObject(buf.toString(Charsets.UTF_8))
            require(m.getInt("format")==1 && m.getString("mode")=="real" && m.getString("kind") in listOf("manual","auto","safety")){"Backup incompatível."}
            Instant.parse(m.getString("createdAt"))
            val entries=m.getJSONArray("entries");require(entries.length() in 1..25001)
            var total=12L+length
            val names=mutableSetOf<String>()
            for(i in 0 until entries.length()){
                val entry=entries.getJSONObject(i);val name=entry.getString("name");val size=entry.getLong("size");val hash=entry.getString("sha256")
                require(if(i==0) name=="biblioteca.sqlite" else name.matches(Regex("covers/[A-Za-z0-9_-]{1,80}\\.jpg"))){"Entrada de backup inválida."}
                require(names.add(name.lowercase()) && size in 1..(if(i==0)255_000_000L else 8*1024*1024L) && hash.matches(Regex("[0-9a-f]{64}"))){"Entrada de backup inválida."}
                total+=size;require(total<=archive.length()){"Backup incompleto."}
                val file=File(stage,name);file.parentFile?.mkdirs()
                val digest=MessageDigest.getInstance("SHA-256")
                file.outputStream().use{ out ->
                    val chunk=ByteArray(128*1024);var left=size
                    while(left>0){val n=minOf(left,chunk.size.toLong()).toInt();input.readFully(chunk,0,n);out.write(chunk,0,n);digest.update(chunk,0,n);left-=n}
                }
                require(digest.digest().joinToString(""){ "%02x".format(it) }==hash){"Falha de integridade no backup."}
                if(i>0)file.inputStream().use{ require(it.read()==255 && it.read()==216 && it.read()==255){"Capa inválida."} }
            }
            require(total==archive.length() && input.read()==-1){"Tamanho do backup inválido."}
            // Do not retain the optional encrypted IGDB credential envelope on mobile v0.1.
            val local=JSONObject().put("createdAt",m.getString("createdAt")).put("credentialsIncluded",m.has("credentials"))
            File(stage,"manifest.json").writeText(local.toString())
            return local
        }
    }
    private fun readLibrary(dir:File,manifest:JSONObject):Library {
        val db=SQLiteDatabase.openDatabase(File(dir,"biblioteca.sqlite").absolutePath,null,SQLiteDatabase.OPEN_READONLY)
        db.use {
            require(db.version==1){"Versão de biblioteca não suportada."}
            db.rawQuery("PRAGMA quick_check",null).use{c->require(c.moveToFirst()&&c.getString(0)=="ok"){"Banco de dados inválido."}}
            val tables=mutableSetOf<String>()
            db.rawQuery("SELECT name,type,sql FROM sqlite_master WHERE name NOT LIKE 'sqlite_%'",null).use{c->while(c.moveToNext()){
                require(c.getString(1)=="table" && !c.getString(2).startsWith("CREATE VIRTUAL",true));tables.add(c.getString(0))
            }}
            require(tables==setOf("app_settings","games","game_status","completions","expansions")){"Estrutura da biblioteca incompatível."}
            fun setting(key:String)=db.rawQuery("SELECT value FROM app_settings WHERE key=?",arrayOf(key)).use{c->if(c.moveToFirst())c.getString(0)else null}
            require(setting("mode")=="real" && setting("initialized")=="1")
            val status=mutableMapOf<Long,MutableList<String>>()
            db.rawQuery("SELECT game_id,status FROM game_status ORDER BY position",null).use{c->while(c.moveToNext())status.getOrPut(c.getLong(0)){mutableListOf()}.add(c.getString(1))}
            val history=mutableMapOf<Long,MutableList<Completion>>()
            db.rawQuery("SELECT game_id,date_text,time_text,platform FROM completions ORDER BY position",null).use{c->while(c.moveToNext())history.getOrPut(c.getLong(0)){mutableListOf()}.add(Completion(c.getString(1),c.getString(2),c.getString(3)))}
            val dlcs=mutableMapOf<Long,MutableList<Expansion>>()
            db.rawQuery("SELECT game_id,name,status FROM expansions ORDER BY position",null).use{c->while(c.moveToNext())dlcs.getOrPut(c.getLong(0)){mutableListOf()}.add(Expansion(c.getString(1),c.getString(2)))}
            val games=mutableListOf<Game>()
            db.rawQuery("SELECT * FROM games ORDER BY added_at DESC,id DESC",null).use{ c->while(c.moveToNext()){
                val id=c.getLong(c.getColumnIndexOrThrow("id"));require(id>0 && c.string("source")=="igdb" && c.string("source_id")==id.toString())
                val m=JSONObject(c.string("metadata"));val name=m.getString("name");require(name.isNotBlank() && name.length<=300)
                val coverId=m.optString("coverId","").takeUnless{it.isBlank()||it=="null"}
                val cover=coverId?.let{ require(it.matches(Regex("[A-Za-z0-9_-]{1,80}")));File(dir,"covers/$it.jpg").also{f->require(f.isFile){"Capa ausente no backup."}} }
                val platformsColumn=c.getColumnIndex("my_platforms")
                val platforms=if(platformsColumn>=0&&!c.isNull(platformsColumn))JSONArray(c.getString(platformsColumn)).strings()else listOf(c.string("played")).filter{it.isNotBlank()}
                val statuses=status[id].orEmpty()
                require(statuses.all{it in listOf("finished","playing","paused","next","owned","abandoned","wishlist")} && (statuses.isNotEmpty()||c.flag("trashed")))
                games.add(Game(id,name,cover,m.optString("year").takeUnless{it=="null"}.orEmpty(),m.optJSONArray("genres")?.strings().orEmpty(),platforms,
                    statuses,c.number("rating"),c.number("hours"),c.flag("favorite"),c.flag("complete"),c.flag("trashed"),c.string("notes"),
                    m.optJSONArray("summary")?.optString(0).orEmpty(),history[id].orEmpty(),dlcs[id].orEmpty(),m.optJSONArray("platforms")?.strings().orEmpty()))
            }}
            val receipts=mutableMapOf<String,String>();db.rawQuery("SELECT key,value FROM app_settings WHERE key LIKE 'sync_receipt_%'",null).use{c->while(c.moveToNext())receipts[c.getString(0).removePrefix("sync_receipt_")]=c.getString(1)}
            return Library(games,manifest.getString("createdAt"),manifest.optBoolean("credentialsIncluded"),setting("theme")?:"dark",dir,setting("sync_library_id"),receipts)
        }
    }
}
