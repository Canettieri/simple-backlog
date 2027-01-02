package com.canettieri.simplebacklog

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class PendingEdit(val json:JSONObject){
    val id get()=json.getString("opId")
    val libraryId get()=json.getString("libraryId")
    val gameId get()=json.getLong("gameId")
    val changes get()=json.optJSONObject("changes")?:JSONObject()
    val isAdd get()=json.optString("kind")=="add"
    val name get()=json.optString("name")
}
private fun strings(xs:List<String>)=JSONArray(xs)
private fun Game.fields()=JSONObject()
    .put("status",strings(statuses)).put("rating",rating?:JSONObject.NULL).put("hours",hours?:JSONObject.NULL)
    .put("myPlatforms",strings(platforms)).put("notes",notes).put("favorite",favorite).put("complete",complete).put("trash",trashed)
    .put("history",JSONArray(history.map{JSONObject().put("date",it.date).put("time",it.time).put("platform",it.platform)}))
    .put("dlcs",JSONArray(expansions.map{JSONObject().put("name",it.name).put("status",it.status)}))
private fun JSONArray.texts()=(0 until length()).map{getString(it)}
fun PendingEdit.overlay(g:Game):Game{
    val j=g.fields();for(k in changes.keys())j.put(k,changes.get(k))
    return g.copy(statuses=j.getJSONArray("status").texts(),rating=if(j.isNull("rating"))null else j.getDouble("rating"),
        hours=if(j.isNull("hours"))null else j.getDouble("hours"),platforms=j.getJSONArray("myPlatforms").texts(),
        notes=j.getString("notes"),favorite=j.getBoolean("favorite"),complete=j.getBoolean("complete"),trashed=j.getBoolean("trash"),
        history=j.getJSONArray("history").let{a->(0 until a.length()).map{a.getJSONObject(it).let{h->Completion(h.getString("date"),h.getString("time"),h.getString("platform"))}}},
        expansions=j.getJSONArray("dlcs").let{a->(0 until a.length()).map{a.getJSONObject(it).let{d->Expansion(d.getString("name"),d.getString("status"))}}})
}
class SyncQueue(context:Context){
    private val coverDir=java.io.File(context.filesDir,"catalog-covers")
    private val prefs=context.getSharedPreferences("sync_queue_v1",Context.MODE_PRIVATE)
    @Synchronized fun list():List<PendingEdit> = prefs.all.values.map{PendingEdit(JSONObject(it as String))}
    @Synchronized fun reconcile(l:Library){val editor=prefs.edit();for(p in list())if(p.libraryId==l.syncId&&l.receipts[p.id]=="applied")editor.remove(p.id);check(editor.commit())}
    @Synchronized fun save(libraryId:String,base:Game,updated:Game,replace:PendingEdit?=null){
        require(list().none{it.gameId==base.id&&it.id!=replace?.id})
        val a=base.fields();val b=updated.fields();val before=JSONObject();val after=JSONObject()
        for(k in a.keys())if(a.get(k).toString()!=b.get(k).toString()){before.put(k,a.get(k));after.put(k,b.get(k))}
        val editor=prefs.edit()
        if(replace!=null)editor.remove(replace.id)
        if(after.length()>0){
            val id=UUID.randomUUID().toString()
            val op=JSONObject().put("version",1).put("libraryId",libraryId).put("opId",id).put("gameId",base.id).put("base",before).put("changes",after)
            require(op.toString().toByteArray(Charsets.UTF_8).size<=1_500_000)
            editor.putString(id,op.toString())
        }
        check(editor.commit())
    }
    @Synchronized fun add(libraryId:String,g:CatalogGame,status:List<String>,platforms:List<String>,completion:Completion?){
        require(list().none{it.gameId==g.id})
        val id=UUID.randomUUID().toString()
        val op=JSONObject().put("version",1).put("kind","add").put("createdAt",System.currentTimeMillis()).put("opId",id).put("libraryId",libraryId).put("gameId",g.id).put("name",g.name)
            .put("status",JSONArray(status)).put("myPlatforms",JSONArray(platforms))
        op.put("local",g.localJson())
        completion?.let{op.put("completion",JSONObject().put("date",it.date).put("time",it.time).put("platform",it.platform))}
        check(prefs.edit().putString(id,op.toString()).commit())
    }
    fun localGame(p:PendingEdit):Game?{
        if(!p.isAdd)return null
        val j=p.json.optJSONObject("local")?:return null
        val cover=j.optString("coverId").takeIf{it.matches(Regex("[A-Za-z0-9_-]{1,80}"))}?.let{java.io.File(coverDir,it+".jpg").takeIf{f->f.isFile}}
        val history=p.json.optJSONObject("completion")?.let{listOf(Completion(it.getString("date"),it.getString("time"),it.getString("platform")))}.orEmpty()
        return Game(p.gameId,p.name,cover,j.optString("year"),j.getJSONArray("genres").texts(),p.json.getJSONArray("myPlatforms").texts(),p.json.getJSONArray("status").texts(),null,null,false,false,false,"",j.optString("summary"),history,j.getJSONArray("dlcs").texts().map{Expansion(it,"notPlayed")},j.getJSONArray("platforms").texts())
    }
    fun displayed(l:Library?,pending:List<PendingEdit>):List<Game>{
        if(l==null)return emptyList()
        val existing=l.games.map{g->pending.firstOrNull{!it.isAdd&&it.gameId==g.id&&l.receipts[it.id]==null}?.overlay(g)?:g}
        val additions=pending.filter{it.isAdd&&it.libraryId==l.syncId&&l.receipts[it.id]==null&&l.games.none{g->g.id==it.gameId}}.sortedByDescending{it.json.optLong("createdAt",0)}.mapNotNull{localGame(it)}
        return additions+existing
    }
    @Synchronized fun resolve(libraryId:String,g:Game,p:PendingEdit,mobile:Set<String>){
        val selected=JSONObject()
        for(k in mobile)if(p.changes.has(k))selected.put(k,p.changes.get(k))
        val updated=PendingEdit(JSONObject(p.json.toString()).put("changes",selected)).overlay(g)
        val originalHistory=p.json.optJSONObject("base")?.optJSONArray("history")
        val additions=if("history" in mobile)updated.history.drop(originalHistory?.length()?:0) else emptyList()
        val merged=updated.copy(history=g.history+additions.filter{it !in g.history},
            expansions=g.expansions.map{d->updated.expansions.find{it.name==d.name}?:d})
        require(merged.trashed||merged.statuses.isNotEmpty()){"Selecione uma classificação."}
        require(validClassifications(merged.statuses)){"Classificações incompatíveis."}
        require("finished" !in merged.statuses||merged.history.isNotEmpty()){"Escolha também o histórico de conclusão."}
        save(libraryId,g,merged,p)
    }
    @Synchronized fun discard(p:PendingEdit){check(prefs.edit().remove(p.id).commit())}
}

data class FieldConflict(val key:String,val computer:String,val mobile:String)
fun PendingEdit.comparison(g:Game):List<FieldConflict>{
    val current=g.fields()
    fun display(k:String,v:Any):String{
        if(v==JSONObject.NULL)return "Não informado"
        if(v is Boolean)return if(v)"Sim" else "Não"
        if(v is JSONArray)return (0 until v.length()).joinToString("\n"){i->
            val x=v.get(i)
            if(x is JSONObject)when(k){
                "history"->listOf(x.optString("date").ifBlank{"Sem data"},x.optString("time"),x.optString("platform")).filter{it.isNotBlank()}.joinToString(" • ")
                "dlcs"->x.optString("name")+": "+(mapOf("notPlayed" to "Não jogado","inProgress" to "Jogando","done" to "Concluído")[x.optString("status")]?:x.optString("status"))
                else->x.toString()
            }else if(k=="status")mapOf("playing" to "Jogando","next" to "Próximos","owned" to "Adquiridos","wishlist" to "Lista de desejos","finished" to "Finalizados","paused" to "Pausados","abandoned" to "Abandonados")[x.toString()]?:x.toString()
            else x.toString()
        }.ifBlank{"Não informado"}
        return v.toString().ifBlank{"Não informado"}
    }
    return changes.keys().asSequence().map{FieldConflict(it,display(it,current.get(it)),display(it,changes.get(it)))}.toList()
}
data class CatalogGame(val id:Long,val name:String,val year:String,val platforms:List<String>,val coverId:String="",val genres:List<String> = emptyList(),val summary:String="",val dlcs:List<String> = emptyList()){
    fun localJson()=JSONObject().put("year",year).put("coverId",coverId).put("genres",JSONArray(genres)).put("summary",summary).put("dlcs",JSONArray(dlcs)).put("platforms",JSONArray(platforms))
}
private fun incompatibleClassifications(key:String)=if(key=="wishlist")listOf("finished","playing","paused","abandoned","next","owned") else listOf("wishlist")+when(key){
    "playing"->listOf("paused","abandoned","next")
    "paused"->listOf("playing","abandoned")
    "abandoned"->listOf("playing","paused")
    "next"->listOf("playing")
    else->emptyList()
}
fun validClassifications(status:List<String>)=status.none{key->incompatibleClassifications(key).any{it in status}}
fun toggleClassification(status:List<String>,key:String,chosen:Boolean)=if(!chosen)status-key else (status-incompatibleClassifications(key).toSet())+key