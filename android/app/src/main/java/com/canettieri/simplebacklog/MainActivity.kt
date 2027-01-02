package com.canettieri.simplebacklog

import android.content.Intent
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val labels=linkedMapOf("all" to "Biblioteca","finished" to "Finalizados","playing" to "Jogando","paused" to "Pausados","abandoned" to "Abandonados","next" to "Próximos a jogar","owned" to "Adquiridos","wishlist" to "Lista de desejos","favorite" to "Favoritos","trash" to "Lixeira")
private val statusColors=mapOf("finished" to Color(0xFF1D989A),"playing" to Color(0xFF2D62AC),"paused" to Color(0xFF9870D6),"abandoned" to Color(0xFFEB5B2D),"next" to Color(0xFFFCC01A),"owned" to Color(0xFF536276),"wishlist" to Color(0xFFC74B88))
private val statusIcons=mapOf("all" to R.drawable.ic_slb_library,"finished" to R.drawable.ic_slb_finished,"playing" to R.drawable.ic_slb_playing,"paused" to R.drawable.ic_slb_paused,"abandoned" to R.drawable.ic_slb_abandoned,"next" to R.drawable.ic_slb_next,"owned" to R.drawable.ic_slb_owned,"wishlist" to R.drawable.ic_slb_wishlist,"favorite" to R.drawable.ic_slb_favorites,"trash" to R.drawable.ic_slb_trash)
private val light=lightColorScheme(primary=Color(0xFF2D62AC),onPrimary=Color.White,primaryContainer=Color(0xFFE5EDF9),onPrimaryContainer=Color(0xFF182132),surface=Color.White,background=Color(0xFFF7F7F2),onBackground=Color(0xFF232D57),onSurface=Color(0xFF111111),surfaceVariant=Color(0xFFEAF0F5),onSurfaceVariant=Color(0xFF536078),outlineVariant=Color(0xFFD4DBE5))
private val dark=darkColorScheme(primary=Color(0xFF9DB9FF),onPrimary=Color(0xFF142A50),primaryContainer=Color(0xFF2D62AC),onPrimaryContainer=Color.White,surface=Color(0xFF1D263A),background=Color(0xFF141A2A),onBackground=Color(0xFFF7F7F2),onSurface=Color(0xFFF7F7F2),surfaceVariant=Color(0xFF29354E),onSurfaceVariant=Color(0xFFB0BDD2),outlineVariant=Color(0xFF35435F))
@Composable private fun SlbIcon(id:Int,description:String?=null,tint:Color=LocalContentColor.current,modifier:Modifier=Modifier.size(22.dp)){
    Icon(painterResource(id),contentDescription=description,tint=tint,modifier=modifier)
}
@Composable private fun Brand(){
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
        Image(painterResource(R.drawable.app_icon),contentDescription=null,modifier=Modifier.size(38.dp))
        Column{Text("Simple",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold);Text("BACKLOG",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
    }
}
private val libraryOrders=linkedMapOf("recent" to "Mais recentes primeiro","playingFirst" to "Jogando primeiro","alphabetical" to "Ordem alfabética (A–Z)","rating" to "Melhor avaliados","hours" to "Mais jogados","release" to "Ano de lançamento","lastFinished" to "Finalizados recentemente","oldest" to "Adicionados mais antigos")
private fun orderedGames(games:List<Game>,order:String):List<Game> = when(order){
    "alphabetical"->{
        val collator=java.text.Collator.getInstance(java.util.Locale.forLanguageTag("pt-BR")).apply{strength=java.text.Collator.PRIMARY}
        games.sortedWith(Comparator{a,b->collator.compare(a.name,b.name)})
    }
    "playingFirst"->games.sortedByDescending{"playing" in it.statuses}
    "rating"->games.sortedWith(compareByDescending<Game>{it.rating})
    "hours"->games.sortedWith(compareByDescending<Game>{it.hours})
    "release"->games.sortedWith(compareByDescending<Game>{it.year.toIntOrNull()})
    "lastFinished"->games.sortedByDescending{g->g.history.map{it.date}.maxOrNull().orEmpty()}
    "oldest"->games.asReversed()
    else->games
}
private fun matchesFilter(g:Game,filter:String,showWishlist:Boolean=false)=if(filter=="trash")g.trashed else !g.trashed&&((filter=="all"||filter=="favorite"&&g.favorite)&&(showWishlist||"wishlist" !in g.statuses)||filter in g.statuses)
private fun internetAvailable(context:Context):Boolean = runCatching {
    val manager=context.getSystemService(ConnectivityManager::class.java)
    val caps=manager.getNetworkCapabilities(manager.activeNetwork)
    caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)==true &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}.getOrDefault(true)

private fun networkInterrupted(error:Throwable):Boolean = generateSequence(error){it.cause?.takeUnless{cause->cause===it}}.take(8).any{
    it is java.net.UnknownHostException || it is java.net.NoRouteToHostException ||
        it is java.net.ConnectException || it is java.net.SocketTimeoutException || it is java.net.SocketException
}
private class OfflineException:Exception()
class MainActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{SimpleBacklog()}}
}
@Composable private fun SimpleBacklog(){
    val context=LocalContext.current
    val repo=remember{LibraryRepository(context)}
    val drive=remember{OneDrive(context)}
    val queue=remember{SyncQueue(context)}
    val igdb=remember{Igdb(context)}
    var igdbReady by remember{mutableStateOf(igdb.configured)}
    var configureIgdb by remember{mutableStateOf(false)}
    var envelope by remember{mutableStateOf<org.json.JSONObject?>(null)}
    var pending by remember{mutableStateOf(queue.list())}
    var syncReady by remember{mutableStateOf(false)}
    var remoteSignature by remember{mutableStateOf("")}
    var editing by remember{mutableStateOf<Game?>(null)}
    var editDraft by remember{mutableStateOf<Game?>(null)}
    var editReplace by remember{mutableStateOf<PendingEdit?>(null)}
    var resolution by remember{mutableStateOf<PendingEdit?>(null)}
    var catalogQuery by remember{mutableStateOf("")}
    var catalogResults by remember{mutableStateOf<List<CatalogGame>?>(null)}
    var adding by remember{mutableStateOf<CatalogGame?>(null)}
    var discardEdit by remember{mutableStateOf<PendingEdit?>(null)}
    val sent=remember{mutableStateMapOf<String,Long>()}
    val scope=rememberCoroutineScope()
    var library by remember{mutableStateOf<Library?>(null)}
    var darkTheme by remember{mutableStateOf(true)}
    var connected by remember{mutableStateOf(drive.connected)}
    var busy by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var problem by remember{mutableStateOf<String?>(null)}
    var online by remember{mutableStateOf(internetAvailable(context))}
    var networkNotice by remember{mutableStateOf(false)}
    var login by remember{mutableStateOf<DeviceLogin?>(null)}
    var job by remember{mutableStateOf<Job?>(null)}
    var filter by remember{mutableStateOf("all")}
    var query by remember{mutableStateOf("")}
    var page by remember{mutableStateOf("library")}
    var selected by remember{mutableStateOf<Game?>(null)}
    val prefs=remember{context.getSharedPreferences("appearance",0)}
    var showWishlist by remember{mutableStateOf(prefs.getBoolean("showWishlist",false))}
    var libraryOrder by remember{mutableStateOf(prefs.getString("libraryOrder","recent")?.takeIf{it in libraryOrders}?:"recent")}
    var orderMenu by remember{mutableStateOf(false)}
    val conflicts=pending.count{library?.receipts?.get(it.id) in listOf("conflict","missing","duplicate")}
    fun setLibrary(value:Library){
        library=value;queue.reconcile(value);pending=queue.list()
        selected=selected?.let{old->queue.displayed(value,pending).find{it.id==old.id}};sent.keys.retainAll(pending.map{it.id}.toSet())
        if(!prefs.contains("dark"))darkTheme=value.theme!="light"
    }
    LaunchedEffect(Unit){
        try{
            val cached=withContext(Dispatchers.IO){repo.current()}
            if(cached!=null){setLibrary(cached);syncReady=cached.syncId!=null&&prefs.getString("syncId",null)==cached.syncId}
            darkTheme=prefs.getBoolean("dark",darkTheme)
        }catch(_:Exception){problem="Não foi possível abrir a biblioteca local. Importe o backup novamente."}
    }
    fun requireInternet(){
        online=internetAvailable(context)
        if(!online)throw OfflineException()
    }
    fun cloudFailure(e:Exception){
        online=internetAvailable(context)
        if(e is OfflineException||networkInterrupted(e)||!online){
            networkNotice=true
            problem=null
            message=""
        }else{
            networkNotice=false
            // Keep application-level explanations; never display raw host names, URLs or exception details.
            problem=if(e is IllegalStateException||e is IllegalArgumentException) e.message?.takeIf{it.isNotBlank()&&!it.contains("http",true)&&!it.contains("host",true)&&!it.startsWith("Failed requirement") }?.take(180)
                ?: "Não foi possível sincronizar agora. Tente novamente." else "Não foi possível comunicar com o OneDrive. Tentaremos novamente."
            message=""
        }
    }
    fun igdbFailure(e:Exception){
        if(e is OfflineException||networkInterrupted(e)||!internetAvailable(context)){cloudFailure(e)}
        else{message="";problem=if(e is IllegalStateException||e is IllegalArgumentException)e.message?.takeIf{!it.contains("http",true)&&!it.contains("host",true)&&!it.startsWith("Failed requirement")}?.take(200)?:"Não foi possível consultar a IGDB." else "Não foi possível consultar a IGDB. Tente novamente."}
    }
    fun searchCatalog(){
        if(busy||!igdbReady||catalogQuery.trim().length<3)return
        val q=catalogQuery.trim()
        busy=true;problem=null;catalogResults=null
        job=scope.launch{
            try{
                requireInternet();message="Buscando na IGDB..."
                catalogResults=withContext(Dispatchers.IO){igdb.search(q)}
                message=""
            }catch(e:CancellationException){message="Busca cancelada.";throw e}
            catch(e:Exception){igdbFailure(e)}
            finally{busy=false}
        }
    }
    fun saveIgdb(client:String?,secret:String?,password:String?){
        if(busy)return
        val enc=envelope
        busy=true;problem=null;message="Validando credenciais da IGDB..."
        job=scope.launch{
            try{
                requireInternet()
                withContext(Dispatchers.IO){
                    val c=if(password!=null&&enc!=null)unlockIgdb(enc,password) else IgdbCredentials(client.orEmpty().trim(),secret.orEmpty().trim())
                    igdb.configure(c)
                }
                igdbReady=true;configureIgdb=false;envelope=null;message="IGDB conectada neste dispositivo."
            }catch(e:CancellationException){throw e}
            catch(e:Exception){igdbFailure(e)}
            finally{busy=false;igdbReady=igdb.configured}
        }
    }
    fun importCloudCredentials(){
        if(busy||!connected)return
        busy=true;problem=null;message="Buscando backup no OneDrive..."
        job=scope.launch{
            val file=File.createTempFile("igdb-backup-",".slbbackup",context.cacheDir)
            try{
                requireInternet()
                envelope=withContext(Dispatchers.IO){
                    val b=drive.latest(false)?:error("Nenhum backup do PC encontrado no OneDrive.")
                    drive.download(b,file){}
                    readCredentialEnvelope(file.inputStream())
                }
                message="Digite a senha do backup.";configureIgdb=false
            }catch(e:CancellationException){throw e}
            catch(e:Exception){cloudFailure(e)}
            finally{file.delete();busy=false}
        }
    }
    suspend fun uploadPending(force:Boolean=false){
        if(!connected||!syncReady)return
        val id=library?.syncId?:return
        for(p in pending.filter{it.libraryId==id&&library?.receipts?.get(it.id)==null}){
            val last=sent[p.id]
            if(!force&&last!=null&&System.currentTimeMillis()-last<60000)continue
            withContext(Dispatchers.IO){drive.uploadEdit(p)}
            sent[p.id]=System.currentTimeMillis()
        }
    }
    suspend fun downloadLatest(force:Boolean=false) {
        requireInternet()
        uploadPending(force)
        message="Verificando OneDrive."
        val b=withContext(Dispatchers.IO){drive.latest()} ?: error("Nenhum backup encontrado. Envie um backup no PC primeiro.")
        val signature=b.id+":"+b.tag+":"+b.size
        val canonical=b.name.startsWith("slb-sync-")
        val expected=pending.firstOrNull()?.libraryId
        if(expected!=null)check(b.name=="slb-sync-$expected.slbbackup"){"A biblioteca de sincronização não está disponível. Suas edições estão guardadas."}
        if(force||remoteSignature!=signature||library==null){
            val file=File.createTempFile("cloud-",".slbbackup",context.cacheDir)
            try{
                message="Baixando biblioteca."
                withContext(Dispatchers.IO){drive.download(b,file){}}
                val value=withContext(Dispatchers.IO){repo.importBackup(file,expected?:if(canonical)b.name.removePrefix("slb-sync-").removeSuffix(".slbbackup") else null)}
                if(canonical)check(b.name=="slb-sync-${value.syncId}.slbbackup"){"Biblioteca de sincronização inválida."}
                setLibrary(value);remoteSignature=signature
                syncReady=canonical&&value.syncId!=null
                prefs.edit().putString("syncId",if(syncReady)value.syncId else null).apply()
            }finally{file.delete()}
        }
        if(canonical)uploadPending()
        networkNotice=false;online=true
        val conflicts=pending.count{library?.receipts?.get(it.id) in listOf("conflict","missing","duplicate")}
        message=when{
            conflicts>0->"$conflicts edição(ões) precisam de revisão."
            pending.isNotEmpty()->if(pending.all{sent.containsKey(it.id)})"Enviado ao OneDrive. Aguardando o PC." else "Alterações guardadas no celular. Aguardando envio."
            syncReady->"Biblioteca sincronizada."
            else->"Biblioteca atualizada. Ative a sincronização no PC para editar."
        }
    }
    fun start(connect:Boolean){
        if(busy)return
        busy=true;problem=null
        job=scope.launch{
            try{
                requireInternet()
                if(connect){
                    message="Solicitando código de acesso…"
                    val challenge=withContext(Dispatchers.IO){drive.begin()}
                    login=challenge;message="Aguardando autorização na Microsoft…"
                    withContext(Dispatchers.IO){drive.poll(challenge)}
                    login=null;connected=true
                }
                downloadLatest(true)
            }catch(e:CancellationException){message="Operação cancelada.";throw e}
            catch(e:Exception){cloudFailure(e)}
            finally{connected=drive.connected;login=null;busy=false}
        }
    }
    val credentialsPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null&&!busy){
            busy=true;problem=null
            job=scope.launch{
                try{envelope=withContext(Dispatchers.IO){context.contentResolver.openInputStream(uri)?.let(::readCredentialEnvelope)?:error("Não foi possível abrir o backup.")};configureIgdb=false;message="Digite a senha do backup."}
                catch(e:CancellationException){throw e}
                catch(e:Exception){igdbFailure(e)}
                finally{busy=false}
            }
        }
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){ uri->
        if(uri==null||busy||pending.isNotEmpty())return@rememberLauncherForActivityResult
        busy=true;problem=null
        job=scope.launch{
            val file=File.createTempFile("import-",".slbbackup",context.cacheDir)
            try{
                message="Importando backup local…"
                val value=withContext(Dispatchers.IO){
                    context.contentResolver.openInputStream(uri)?.use{input->file.outputStream().use{out->
                        val buffer=ByteArray(128*1024);var total=0L;while(true){val n=input.read(buffer);if(n<0)break;total+=n;require(total<=255_000_000L){"Arquivo muito grande."};out.write(buffer,0,n)}
                    }} ?: error("Não foi possível ler o arquivo.")
                    repo.importBackup(file)
                }
                setLibrary(value);syncReady=false;remoteSignature="";prefs.edit().remove("syncId").apply();page="library";message="Biblioteca importada."
            }catch(e:CancellationException){throw e}catch(e:Exception){problem=e.message?.take(180) ?: "Não foi possível importar o backup.";message=""}
            finally{file.delete();busy=false}
        }
    }
    LaunchedEffect(connected){
        var ticks=0
        while(true){
            delay(2000)
            val before=online
            online=internetAvailable(context)
            if(!online){
                networkNotice=false
                if(connected&&!busy){message="";problem=null}
                ticks=0
                continue
            }
            if(!connected)continue
            ticks++
            if(!busy && (!before||ticks>=if(pending.isNotEmpty())3 else 8)){
                ticks=0;busy=true
                try{downloadLatest();problem=null}
                catch(e:CancellationException){throw e}
                catch(e:Exception){cloudFailure(e)}
                finally{busy=false;connected=drive.connected}
            }
        }
    }
    MaterialTheme(colorScheme=if(darkTheme)dark else light){
        val drawer=rememberDrawerState(DrawerValue.Closed)
        val displayed=remember(library,pending){queue.displayed(library,pending)}
        fun navigate(destination:String,classification:String="all"){
            selected=null;page=destination
            if(destination=="library"){filter=classification;query=""}
            scope.launch{drawer.close()}
        }
        val connectionLabel=when{
            conflicts>0->"$conflicts conflito(s) para revisar"
            !online||networkNotice->"Sem conexão"
            busy&&connected&&(message.startsWith("Verificando")||message.startsWith("Baixando"))->"Sincronizando..."
            pending.isNotEmpty()->if(pending.all{sent.containsKey(it.id)})"Aguardando PC" else "Aguardando envio"
            connected&&syncReady->"Sincronizado"
            connected->"OneDrive conectado"
            else->"Biblioteca local"
        }
        val connectionColor=when{
            conflicts>0->MaterialTheme.colorScheme.error
            !online||networkNotice->Color(0xFF8B96A8)
            busy||pending.isNotEmpty()->Color(0xFFD8AE3B)
            connected&&syncReady->Color(0xFF22996A)
            else->Color(0xFF8390A5)
        }
        ModalNavigationDrawer(drawerState=drawer,gesturesEnabled=selected==null,drawerContent={
            ModalDrawerSheet(drawerShape=RoundedCornerShape(topEnd=12.dp,bottomEnd=12.dp),drawerContainerColor=MaterialTheme.colorScheme.surface,modifier=Modifier.widthIn(max=300.dp)){
                Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal=12.dp)){
                    Box(Modifier.padding(start=12.dp,top=16.dp,bottom=20.dp)){Brand()}
                    labels.filterKeys{it!="trash"}.forEach{(key,label)->
                        NavigationDrawerItem(label={Text(label)},selected=page=="library"&&filter==key&&selected==null,
                            icon={SlbIcon(statusIcons.getValue(key),tint=statusColors[key]?:MaterialTheme.colorScheme.primary)},
                            badge={Text(displayed.count{matchesFilter(it,key,showWishlist)}.toString(),style=MaterialTheme.typography.labelSmall)},
                            onClick={navigate("library",key)},shape=RoundedCornerShape(8.dp))
                    }
                    HorizontalDivider(Modifier.padding(vertical=10.dp))
                    NavigationDrawerItem(label={Text("Adicionar jogo")},selected=page=="search",icon={SlbIcon(R.drawable.ic_slb_plus)},onClick={navigate("search")},shape=RoundedCornerShape(8.dp))
                    NavigationDrawerItem(label={Text("Estatísticas")},selected=page=="stats",icon={SlbIcon(R.drawable.ic_slb_stats)},onClick={navigate("stats")},shape=RoundedCornerShape(8.dp))
                    NavigationDrawerItem(label={Text("Configurações e OneDrive")},selected=page=="cloud",icon={SlbIcon(R.drawable.ic_slb_settings)},onClick={navigate("cloud")},shape=RoundedCornerShape(8.dp))
                    NavigationDrawerItem(label={Text("Lixeira")},selected=page=="library"&&filter=="trash",icon={SlbIcon(R.drawable.ic_slb_trash)},badge={Text(displayed.count{it.trashed}.toString())},onClick={navigate("library","trash")},shape=RoundedCornerShape(8.dp))
                    HorizontalDivider(Modifier.padding(vertical=10.dp))
                    TextButton(onClick={darkTheme=!darkTheme;prefs.edit().putBoolean("dark",darkTheme).apply()}){
                        SlbIcon(if(darkTheme)R.drawable.ic_slb_sun else R.drawable.ic_slb_moon);Spacer(Modifier.width(12.dp));Text(if(darkTheme)"Modo claro" else "Modo escuro")
                    }
                    Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(connectionColor));Text(connectionLabel,style=MaterialTheme.typography.labelMedium)
                    }
                    Text("v"+(remember{context.packageManager.getPackageInfo(context.packageName,0).versionName}?:""),Modifier.padding(start=14.dp,bottom=14.dp),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }){
        Surface(color=MaterialTheme.colorScheme.background,modifier=Modifier.fillMaxSize()){
            BackHandler(enabled=drawer.isOpen||selected!=null||page!="library"){if(drawer.isOpen)scope.launch{drawer.close()} else if(selected!=null)selected=null else page="library"}
            Column(Modifier.fillMaxSize().safeDrawingPadding()){
                Surface(color=MaterialTheme.colorScheme.surface){
                    Row(Modifier.fillMaxWidth().padding(horizontal=6.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically){
                        IconButton(onClick={if(selected!=null)selected=null else scope.launch{drawer.open()}}){SlbIcon(if(selected!=null)R.drawable.ic_slb_back else R.drawable.ic_slb_menu,if(selected!=null)"Voltar" else "Abrir menu")}
                        Column(Modifier.weight(1f)){
                            Text("Simple Backlog",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                            Row(Modifier.clickable{navigate("cloud")}.padding(vertical=3.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(connectionColor))
                                Text(connectionLabel,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                        if(selected==null)IconButton(onClick={navigate("search")}){SlbIcon(R.drawable.ic_slb_plus,"Adicionar jogo",MaterialTheme.colorScheme.primary)}
                        IconButton(onClick={darkTheme=!darkTheme;prefs.edit().putBoolean("dark",darkTheme).apply()}){SlbIcon(if(darkTheme)R.drawable.ic_slb_sun else R.drawable.ic_slb_moon,if(darkTheme)"Modo claro" else "Modo escuro")}
                    }
                }
                HorizontalDivider()
                if(selected!=null){
                    val g=selected!!
                    val p=pending.firstOrNull{it.gameId==g.id}
                    val conflict=p!=null&&library?.receipts?.get(p.id) in listOf("conflict","missing","duplicate")
                    Detail(if(p!=null&&!p.isAdd&&!conflict)p.overlay(g) else g, {selected=null}, syncReady&&p==null, p!=null, conflict,
                        onEdit={editing=g;editDraft=g;editReplace=null},
                        onReview={if(p?.isAdd==true){selected=null;page="cloud"}else resolution=p},
                        onDiscard={discardEdit=p})
                }else{
                    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                    if(page!="library"&&online&&!networkNotice&&message.isNotBlank())Text(message,Modifier.padding(horizontal=20.dp,vertical=6.dp),style=MaterialTheme.typography.bodySmall)
                    problem?.let{Text(it,Modifier.padding(horizontal=20.dp,vertical=6.dp),color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)}
                    when(page){
                        "cloud"->Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                            Text("Configurações",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                            Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(10.dp)){
                                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                    Text("Aparência",fontWeight=FontWeight.Bold)
                                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                        Text("Modo escuro",Modifier.weight(1f));Switch(darkTheme,{darkTheme=it;prefs.edit().putBoolean("dark",it).apply()})
                                    }
                                    HorizontalDivider()
                                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Incluir lista de desejos na biblioteca",Modifier.weight(1f));Switch(showWishlist,{showWishlist=it;prefs.edit().putBoolean("showWishlist",it).apply()})}
                                    HorizontalDivider()
                                    Text("Fonte de dados · IGDB",fontWeight=FontWeight.Bold)
                                    Text(if(igdbReady)"Conectada" else "Não configurada",style=MaterialTheme.typography.bodySmall)
                                    OutlinedButton(onClick={configureIgdb=true},enabled=!busy,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(8.dp)){Text("Configurar IGDB")}
                                }
                            }
                            Text("Backup na nuvem",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                            Card(Modifier.fillMaxWidth()){
                                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                                    Text(if(connected)"OneDrive conectado" else "Conecte sua conta Microsoft",fontWeight=FontWeight.SemiBold)
                                    Text("A sincronização atualiza sua biblioteca automaticamente. Alterações feitas aqui ficam guardadas até o PC processá-las.",style=MaterialTheme.typography.bodyMedium)
                                    Button(onClick={start(!connected)},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(if(connected)"Atualizar biblioteca" else "Conectar ao OneDrive")}
                                    if(connected)OutlinedButton(onClick={drive.disconnect();connected=false;syncReady=false;networkNotice=false;remoteSignature="";message="OneDrive desconectado. A biblioteca local foi mantida.";problem=null},enabled=!busy&&pending.isEmpty(),modifier=Modifier.fillMaxWidth()){Text("Desconectar")}
                                }
                            }
                            Text("Edições pendentes",fontWeight=FontWeight.SemiBold)
                            if(pending.isEmpty())Text("Nenhuma edição pendente.")
                            pending.forEach{p->
                                val g=library?.games?.find{it.id==p.gameId}
                                val receipt=library?.receipts?.get(p.id)
                                Text((g?.name?:p.name.takeIf{it.isNotBlank()}?:"Jogo #${p.gameId}")+" — "+when(receipt){"conflict","missing","duplicate"->"Requer revisão";else->if(sent.containsKey(p.id))"Enviado ao OneDrive — aguardando PC" else "Guardado no celular — aguardando envio"})
                                if(!p.isAdd&&g!=null&&receipt=="conflict")TextButton(onClick={resolution=p}){Text("Revisar")}
                                if(receipt in listOf("conflict","missing","duplicate"))TextButton(onClick={discardEdit=p}){Text(if(p.isAdd)"Descartar pedido" else "Usar versão do PC")}
                            }
                            Text("Cópia local",fontWeight=FontWeight.SemiBold)
                            Text(library?.let{"Backup de "+formatDate(it.createdAt)}?:"Nenhum backup importado.")
                            if(library?.credentialsIncluded==true)Text("Este backup contém credenciais IGDB criptografadas. Importe-as na tela Adicionar jogo.",style=MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick={picker.launch(arrayOf("*/*"))},enabled=!busy&&pending.isEmpty(),modifier=Modifier.fillMaxWidth()){Text("Importar arquivo de backup")}
                        }
                        "search"->Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                            Text("Adicionar jogo",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                            Text(if(igdbReady)"Pesquisa direta na IGDB, mesmo com o PC desligado." else "Configure a IGDB uma vez neste celular. As credenciais ficam protegidas no dispositivo.",style=MaterialTheme.typography.bodySmall)
                            TextButton(onClick={configureIgdb=true},enabled=!busy){Text(if(igdbReady)"Configurar IGDB" else "Conectar IGDB")}
                            OutlinedTextField(catalogQuery,{catalogQuery=it.take(120)},Modifier.fillMaxWidth(),label={Text("Nome do jogo")},singleLine=true)
                            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                Button(onClick={searchCatalog()},enabled=!busy&&online&&igdbReady&&catalogQuery.trim().length>=3){Text("Pesquisar")}
                                if(busy)TextButton(onClick={job?.cancel()}){Text("Cancelar")}
                            }
                            catalogResults?.let{results->
                                if(results.isEmpty())Text("Nenhum jogo encontrado.")
                                androidx.compose.foundation.lazy.LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){
                                    items(results,key={it.id}){g->
                                        val exists=library?.games?.any{it.id==g.id}==true
                                        val waiting=pending.any{it.gameId==g.id}
                                        Card(Modifier.fillMaxWidth()){
                                            Column(Modifier.padding(12.dp)){
                                                Text(g.name,fontWeight=FontWeight.Bold)
                                                Text(listOf(g.year,g.platforms.joinToString(" • ")).filter{it.isNotBlank()}.joinToString(" • "),style=MaterialTheme.typography.bodySmall)
                                                TextButton(onClick={adding=g},enabled=!busy&&!exists&&!waiting&&syncReady){Text(if(exists)"Já na biblioteca" else if(waiting)"Adição pendente" else "Adicionar")}
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        "stats"->Stats(library?.copy(games=queue.displayed(library,pending)))
                        else->{
                            if(library==null){
                                Column(Modifier.fillMaxSize().padding(28.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                                    Text("Sua biblioteca, no celular",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                                    Spacer(Modifier.height(8.dp))
                                    Text("Conecte o OneDrive para baixar o backup do Simple Backlog.",style=MaterialTheme.typography.bodyMedium)
                                    Spacer(Modifier.height(20.dp))
                                    Button(onClick={page="cloud";start(!connected)},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(if(connected)"Baixar biblioteca" else "Conectar ao OneDrive")}
                                    TextButton(onClick={picker.launch(arrayOf("*/*"))},enabled=!busy){Text("Importar backup de arquivo")}
                                }
                            }else{
                                val filtered=remember(displayed,filter,query,libraryOrder,showWishlist){orderedGames(displayed.filter{g->matchesFilter(g,filter,showWishlist)&&g.name.contains(query,true)},libraryOrder)}
                                Row(Modifier.fillMaxWidth().padding(start=16.dp,end=10.dp,top=14.dp,bottom=4.dp),verticalAlignment=Alignment.CenterVertically){
                                    Column(Modifier.weight(1f)){
                                        Text(labels[filter]?:"Biblioteca",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                                        Text(if(filtered.size==1)"1 jogo" else "${filtered.size} jogos",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick={start(!connected)},enabled=!busy){SlbIcon(R.drawable.ic_slb_refresh,"Atualizar biblioteca")}
                                }
                                OutlinedTextField(query,{query=it},Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=6.dp),placeholder={Text("Pesquisar jogos")},leadingIcon={SlbIcon(R.drawable.ic_slb_search)},singleLine=true,shape=RoundedCornerShape(10.dp))
                                Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),horizontalArrangement=Arrangement.End,verticalAlignment=Alignment.CenterVertically){
                                    Text("Ordenar por",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(6.dp))
                                    Box{
                                        TextButton(onClick={orderMenu=true},contentPadding=PaddingValues(horizontal=8.dp,vertical=4.dp)){
                                            Text(libraryOrders.getValue(libraryOrder),style=MaterialTheme.typography.labelMedium)
                                            Spacer(Modifier.width(4.dp));Text("▾",style=MaterialTheme.typography.labelMedium)
                                        }
                                        DropdownMenu(expanded=orderMenu,onDismissRequest={orderMenu=false}){
                                            libraryOrders.forEach{(key,label)->DropdownMenuItem(text={Text(label)},onClick={libraryOrder=key;prefs.edit().putString("libraryOrder",key).apply();orderMenu=false},trailingIcon={if(libraryOrder==key)Text("✓",color=MaterialTheme.colorScheme.primary)})}
                                        }
                                    }
                                }
                                if(filtered.isEmpty())Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Text("Nenhum jogo nesta lista.")}
                                else LazyVerticalGrid(GridCells.Adaptive(105.dp),contentPadding=PaddingValues(horizontal=16.dp,vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
                                    items(filtered,key={it.id}){g->GameCard(g,pending.any{it.gameId==g.id&&library?.receipts?.get(it.id)=="conflict"},pending.any{it.isAdd&&it.gameId==g.id&&library?.receipts?.get(it.id)==null}){selected=library?.games?.find{it.id==g.id}?:g}}
                                }
                            }
                        }
                    }
                }
            }
        }
        }
        resolution?.let{p->
            val g=library?.games?.find{it.id==p.gameId}
            if(g!=null)ConflictDialog(g,p,{resolution=null}){mobile->
                queue.resolve(library?.syncId?:error("Sincronização indisponível."),g,p,mobile)
                pending=queue.list();resolution=null;message="Resolução salva. Aguardando sincronização."
            }
        }
        if(configureIgdb)IgdbConfigDialog(igdbReady,busy,{configureIgdb=false},{id,secret->saveIgdb(id,secret,null)},
            {configureIgdb=false;credentialsPicker.launch(arrayOf("*/*"))},
            {configureIgdb=false;importCloudCredentials()},connected,
            {igdb.clear();igdbReady=false;configureIgdb=false;catalogResults=null})
        envelope?.let{BackupPasswordDialog(busy,{envelope=null},{password->saveIgdb(null,null,password)},problem)}
        adding?.let{g->CatalogAddDialog(g,{adding=null}){status,platforms,completion->
            val id=library?.syncId
            if(id!=null&&!busy){
                adding=null;busy=true;problem=null;message="Obtendo informações e capa..."
                job=scope.launch{
                    try{
                        requireInternet()
                        val full=withContext(Dispatchers.IO){igdb.details(g)}
                        queue.add(id,full,status,platforms,completion);pending=queue.list()
                        page="library";filter=if("wishlist" in status)"wishlist" else "all";query="";message="Jogo adicionado no celular. Será enviado ao PC automaticamente."
                        try{uploadPending();message=if(pending.any{it.gameId==full.id&&sent.containsKey(it.id)})"Jogo adicionado. Enviado ao OneDrive." else "Jogo guardado no celular. Aguardando envio."}catch(e:CancellationException){throw e}catch(_:Exception){message="Jogo guardado no celular. O envio será tentado novamente."}
                    }catch(e:CancellationException){throw e}
                    catch(e:Exception){igdbFailure(e);adding=g}
                    finally{busy=false}
                }
            }
        }}
        editing?.let{base->
            EditGameDialog(editDraft?:base,{editing=null;editDraft=null;editReplace=null}){updated->
                try{
                    val id=library?.syncId?:error("Sincronização indisponível.")
                    queue.save(id,base,updated,editReplace);pending=queue.list()
                    editing=null;editDraft=null;editReplace=null;message="Alterações salvas. Aguardando sincronização."
                }catch(e:Exception){problem=e.message?.take(180)?: "Não foi possível salvar a edição.";editing=null}
            }
        }
        discardEdit?.let{p->AlertDialog(onDismissRequest={discardEdit=null},title={Text("Descartar edição local?")},text={Text("A versão do computador será mantida.")},confirmButton={Button(onClick={queue.discard(p);pending=queue.list();discardEdit=null}){Text("Descartar")}},dismissButton={TextButton(onClick={discardEdit=null}){Text("Cancelar")}})}
        login?.let{ challenge->
            AlertDialog(onDismissRequest={},title={Text("Autorizar OneDrive")},text={
                Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
                    Text("Abra o site da Microsoft e digite este código:")
                    Text(challenge.code,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                    Text("Volte ao Simple Backlog após autorizar. Não compartilhe o código.")
                }
            },confirmButton={Button(onClick={context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(challenge.url)))}){Text("Abrir Microsoft")}},
            dismissButton={TextButton(onClick={job?.cancel()}){Text("Cancelar")}})
        }
    }
}
private fun formatDate(value:String)=try{DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault()).format(Instant.parse(value))}catch(_:Exception){value}
@Composable private fun Cover(game:Game,modifier:Modifier=Modifier){
    val bitmap by produceState<android.graphics.Bitmap?>(null,game.cover){
        value=withContext(Dispatchers.IO){game.cover?.let{file->
            val options=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeFile(file.path,options)
            var sample=1;while(options.outWidth/sample>600||options.outHeight/sample>900)sample*=2
            BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply{inSampleSize=sample})
        }}
    }
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center){
        bitmap?.let{Image(it.asImageBitmap(),contentDescription=game.name,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop)}
            ?:Text(game.name.take(2).uppercase(),style=MaterialTheme.typography.headlineSmall)
    }
}
@Composable private fun CoverMark(icon:Int,color:Color,description:String,tint:Color=Color.White){
    Box(Modifier.size(24.dp).clip(RoundedCornerShape(5.dp)).background(color),contentAlignment=Alignment.Center){
        SlbIcon(icon,description,tint,Modifier.size(16.dp))
    }
}
@Composable private fun GameCard(game:Game,conflict:Boolean,adding:Boolean=false,click:()->Unit){
    val shape=RoundedCornerShape(8.dp)
    Column(Modifier.clip(shape).clickable(onClick=click)){
        Box(Modifier.fillMaxWidth().aspectRatio(0.68f)){
            Cover(game,Modifier.fillMaxSize())
            if(!game.trashed){
                Column(Modifier.align(Alignment.TopEnd).padding(5.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
                    game.statuses.sortedBy{listOf("finished","playing","paused","abandoned","next","owned","wishlist").indexOf(it)}.forEach{status->
                        statusIcons[status]?.let{CoverMark(it,statusColors[status]?:Color.DarkGray,labels[status]?:status,if(status=="next"||status=="finished"||status=="abandoned")Color(0xFF182132) else Color.White)}
                    }
                }
                Column(Modifier.align(Alignment.TopStart).padding(5.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
                    if(game.favorite)CoverMark(R.drawable.ic_slb_favorites,Color(0xFFB42E4B),"Favorito")
                    if(game.complete)CoverMark(R.drawable.ic_slb_diamond,Color(0xFFFCC01A),"100% concluído",Color(0xFF232D57))
                }
                if("playing" in game.statuses)Box(Modifier.fillMaxSize().border(2.dp,Color(0xFFFCC01A),RoundedCornerShape(10.dp)))
            }
            if(adding||conflict)Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth(),color=if(conflict)MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer){
                Text(if(conflict)"Conflito" else "Pendente",Modifier.padding(horizontal=5.dp,vertical=4.dp),style=MaterialTheme.typography.labelSmall,color=if(conflict)MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        Text(game.name,Modifier.padding(top=6.dp),style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis)
        if(game.platforms.isNotEmpty())Text(game.platforms.joinToString(" · "),style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable private fun Detail(g:Game,back:()->Unit,canEdit:Boolean,hasPending:Boolean,conflict:Boolean,onEdit:()->Unit,onReview:()->Unit,onDiscard:()->Unit){
    var detailTab by remember(g.id){mutableStateOf(0)}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        
        if(hasPending){Text(if(conflict)"A edição entra em conflito com a versão do PC." else "Alteração salva no celular. Aguardando o PC.",color=if(conflict)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            if(conflict){Button(onClick=onReview){Text("Revisar minha edição")};OutlinedButton(onClick=onDiscard){Text("Usar versão do PC")}}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(16.dp)){
            Cover(g,Modifier.width(110.dp).aspectRatio(0.68f))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)){
                Text(g.name,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                Text(listOf(g.year,g.genres.joinToString(" · ")).filter{it.isNotBlank()}.joinToString(" • "))
                g.statuses.forEach{status->Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){statusIcons[status]?.let{CoverMark(it,statusColors[status]?:Color.DarkGray,labels[status]?:status,if(status=="next"||status=="finished"||status=="abandoned")Color(0xFF182132) else Color.White)};Text(labels[status]?:status,style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.SemiBold)}}
                if(g.favorite)Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){SlbIcon(R.drawable.ic_slb_favorites,tint=Color(0xFFF45B69));Text("Favorito")}
                if(g.complete)Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){SlbIcon(R.drawable.ic_slb_diamond,tint=Color(0xFFC18A22));Text("100% concluído")}
            }
        }
        if(canEdit)Button(onClick=onEdit,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(8.dp)){Text("Editar jogo")}
        Text("Minhas plataformas",fontWeight=FontWeight.Bold)
        Text(g.platforms.joinToString(" · ").ifBlank{"Não informadas"})
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Card(Modifier.weight(1f),shape=RoundedCornerShape(8.dp)){
                Column(Modifier.padding(12.dp)){Text("Minha nota",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant);Text(g.rating?.toString()?:"—",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)}
            }
            Card(Modifier.weight(1f),shape=RoundedCornerShape(8.dp)){
                Column(Modifier.padding(12.dp)){Text("Horas jogadas",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant);Text(g.hours?.toString()?:"—",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)}
            }
        }
        ScrollableTabRow(selectedTabIndex=detailTab,edgePadding=0.dp,containerColor=MaterialTheme.colorScheme.background){
            listOf("Sobre","Anotações","Histórico","Expansões").forEachIndexed{i,title->Tab(selected=i==detailTab,onClick={detailTab=i},text={Text(title)})}
        }
        Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(10.dp)){
            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                when(detailTab){
                    0->Text(g.summary.ifBlank{"Sem informações sobre o jogo."},style=MaterialTheme.typography.bodyMedium)
                    1->Text(g.notes.ifBlank{"Nenhuma anotação registrada."},style=MaterialTheme.typography.bodyMedium)
                    2->if(g.history.isEmpty())Text("Nenhuma conclusão registrada.") else g.history.forEach{Text(listOf(it.date.ifBlank{"Sem data"},it.time,it.platform).filter(String::isNotBlank).joinToString(" · "))}
                    3->if(g.expansions.isEmpty())Text("Nenhuma expansão cadastrada.") else g.expansions.forEach{Text(it.name+" · "+(mapOf("notPlayed" to "Não jogado","inProgress" to "Jogando","done" to "Concluído")[it.status]?:it.status))}
                }
            }
        }
    }
}
@Composable private fun Stats(library:Library?){
    val games=library?.games.orEmpty().filter{!it.trashed&&"wishlist" !in it.statuses}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Text("Estatísticas",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
        if(library==null){Text("Importe uma biblioteca para ver suas estatísticas.");return}
        Card(Modifier.fillMaxWidth()){Column(Modifier.padding(18.dp)){Text("Jogos na biblioteca");Text(games.size.toString(),style=MaterialTheme.typography.displaySmall,fontWeight=FontWeight.Bold)}}
        labels.filterKeys{it in statusColors.keys&&it!="wishlist"}.forEach{(status,label)->
            val count=games.count{status in it.statuses}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(label);Text(count.toString(),fontWeight=FontWeight.Bold)}
            LinearProgressIndicator(progress={if(games.isEmpty())0f else count.toFloat()/games.size},modifier=Modifier.fillMaxWidth(),color=statusColors.getValue(status))
        }
        HorizontalDivider()
        Text("Horas jogadas: "+games.sumOf{it.hours?:0.0})
        Text("Conclusões registradas: "+games.sumOf{it.history.size})
        Text("Favoritos: "+games.count{it.favorite})
        Text("100%: "+games.count{it.complete})
    }
}

@Composable private fun EditGameDialog(g:Game,cancel:()->Unit,save:(Game)->Unit){
    var statuses by remember(g){mutableStateOf(g.statuses)}
    var platforms by remember(g){mutableStateOf(g.platforms)}
    var extraPlatform by remember(g){mutableStateOf("")}
    var rating by remember(g){mutableStateOf(g.rating?.toString()?:"")}
    var hours by remember(g){mutableStateOf(g.hours?.toString()?:"")}
    var notes by remember(g){mutableStateOf(g.notes)}
    var favorite by remember(g){mutableStateOf(g.favorite)}
    var complete by remember(g){mutableStateOf(g.complete)}
    var trash by remember(g){mutableStateOf(g.trashed)}
    var dlcs by remember(g){mutableStateOf(g.expansions)}
    var completion by remember(g){mutableStateOf(false)}
    var completionDate by remember(g){mutableStateOf("")}
    var completionPlatform by remember(g){mutableStateOf("")}
    val nRating=rating.replace(',','.').toDoubleOrNull()
    val nHours=hours.replace(',','.').toDoubleOrNull()
    val requiresCompletion="finished" in statuses && g.history.isEmpty()
    val append=completion||requiresCompletion
    val validDate=completionDate.isBlank()||completionDate.matches(Regex("[0-9]{4}"))||
        runCatching{java.time.LocalDate.parse(completionDate).toString()==completionDate}.getOrDefault(false)
    val valid=(statuses.isNotEmpty()||trash)&&validClassifications(statuses)&&
        (rating.isBlank()||nRating!=null&&nRating in 0.0..10.0)&&(hours.isBlank()||nHours!=null&&nHours in 0.0..999999.0)&&
        (!append||validDate)&&notes.length<=250000&&platforms.size<=100
    AlertDialog(onDismissRequest=cancel,title={Text("Editar "+g.name)},text={
        Column(Modifier.heightIn(max=520.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Text("Classificações",fontWeight=FontWeight.Bold)
            statusColors.keys.filter{it!="wishlist"||"wishlist" in statuses}.forEach{key->
                val checked=key in statuses
                Row(verticalAlignment=Alignment.CenterVertically){
                    Checkbox(checked=checked,onCheckedChange={chosen->
                        statuses=toggleClassification(statuses,key,chosen)
                    })
                    Text(labels[key]?:key)
                }
            }
            Text("Minhas plataformas",fontWeight=FontWeight.Bold)
            (g.availablePlatforms+g.platforms+platforms).distinct().forEach{p->
                Row(verticalAlignment=Alignment.CenterVertically){
                    Checkbox(checked=p in platforms,onCheckedChange={platforms=if(it)platforms+p else platforms-p});Text(p)
                }
            }
            Row(verticalAlignment=Alignment.CenterVertically){
                OutlinedTextField(extraPlatform,{extraPlatform=it.take(250)},Modifier.weight(1f),label={Text("Outra plataforma")},singleLine=true)
                TextButton(enabled=extraPlatform.trim().isNotEmpty()&&extraPlatform.trim() !in platforms&&platforms.size<100,onClick={platforms=platforms+extraPlatform.trim();extraPlatform=""}){Text("Adicionar")}
            }
            OutlinedTextField(rating,{rating=it},label={Text("Nota (0 a 10)")},singleLine=true)
            OutlinedTextField(hours,{hours=it},label={Text("Horas jogadas")},singleLine=true)
            OutlinedTextField(notes,{notes=it},label={Text("Anotações")},minLines=2)
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(favorite,{favorite=it});Text("Favorito")}
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(complete,{complete=it});Text("100% concluído")}
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(trash,{trash=it});Text("Na lixeira")}
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(append,{completion=it},enabled=!requiresCompletion);Text("Registrar conclusão")}
            if(append){
                OutlinedTextField(completionDate,{completionDate=it.take(10)},label={Text("Data (AAAA-MM-DD ou AAAA)")},supportingText={Text("Deixe em branco se não souber a data.")},singleLine=true)
                OutlinedTextField(completionPlatform,{completionPlatform=it.take(250)},label={Text("Plataforma da conclusão")},singleLine=true)
            }
            if(dlcs.isNotEmpty()){
                Text("Expansões",fontWeight=FontWeight.Bold)
                dlcs.forEachIndexed{i,d->
                    Text(d.name)
                    Row(horizontalArrangement=Arrangement.spacedBy(2.dp)){
                        listOf("notPlayed" to "Não jogado","inProgress" to "Jogando","done" to "Concluído").forEach{(v,name)->
                            FilterChip(selected=d.status==v,onClick={dlcs=dlcs.mapIndexed{idx,x->if(idx==i)x.copy(status=v)else x}},label={Text(name,style=MaterialTheme.typography.labelSmall)})
                        }
                    }
                }
            }
            if(!valid)Text("Confira classificações, nota, horas e data.",color=MaterialTheme.colorScheme.error)
        }
    },confirmButton={Button(enabled=valid,onClick={
        if(append&&"wishlist" in statuses)statuses=toggleClassification(statuses,"finished",true)
        val history=if(append)g.history+Completion(completionDate,"",completionPlatform.trim()) else g.history
        save(g.copy(statuses=statuses,platforms=platforms,rating=nRating,hours=nHours,notes=notes,favorite=favorite,complete=complete,trashed=trash,history=history,expansions=dlcs))
    }){Text("Salvar")}},dismissButton={TextButton(onClick=cancel){Text("Cancelar")}})
}

@Composable private fun ConflictDialog(g:Game,p:PendingEdit,cancel:()->Unit,save:(Set<String>)->Unit){
    val fields=p.comparison(g)
    val labels=mapOf("status" to "Classificações","rating" to "Nota","hours" to "Horas jogadas","myPlatforms" to "Minhas plataformas","notes" to "Anotações","favorite" to "Favorito","complete" to "100% concluído","trash" to "Na lixeira","history" to "Histórico (novas conclusões serão mescladas)","dlcs" to "Expansões")
    var choices by remember(p.id,g){mutableStateOf<Map<String,Boolean>>(emptyMap())}
    var error by remember(p.id){mutableStateOf("")}
    AlertDialog(onDismissRequest=cancel,title={Text("Resolver conflito: "+g.name)},text={
        Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Escolha o valor que deseja manter em cada campo.")
            Row {
                TextButton(onClick={choices=fields.associate{it.key to false}}){Text("Tudo do PC")}
                TextButton(onClick={choices=fields.associate{it.key to true}}){Text("Tudo do celular")}
            }
            fields.forEach{f->
                HorizontalDivider();Text(labels[f.key]?:f.key,fontWeight=FontWeight.Bold)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    listOf(false,true).forEach{mobile->
                        Card(Modifier.weight(1f).clickable{choices=choices+(f.key to mobile)}){
                            Column(Modifier.padding(8.dp)){
                                RadioButton(selected=choices[f.key]==mobile,onClick={choices=choices+(f.key to mobile)})
                                Text(if(mobile)"Celular" else "PC",fontWeight=FontWeight.Bold)
                                Text(if(mobile)f.mobile else f.computer,style=MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        }
    },confirmButton={Button(enabled=choices.size==fields.size,onClick={try{save(choices.filterValues{it}.keys)}catch(e:Exception){error=e.message?:"Não foi possível resolver."}}){Text("Confirmar")}},dismissButton={TextButton(onClick=cancel){Text("Cancelar")}})
}

@Composable private fun CatalogAddDialog(g:CatalogGame,cancel:()->Unit,save:(List<String>,List<String>,Completion?)->Unit){
    var status by remember(g){mutableStateOf<List<String>>(emptyList())}
    var platforms by remember(g){mutableStateOf<List<String>>(emptyList())}
    var extra by remember(g){mutableStateOf("")}
    var date by remember(g){mutableStateOf("")}
    var played by remember(g){mutableStateOf("")}
    val finished="finished" in status
    val validDate=date.isBlank()||date.matches(Regex("[0-9]{4}"))||runCatching{java.time.LocalDate.parse(date).toString()==date}.getOrDefault(false)
    AlertDialog(onDismissRequest=cancel,title={Text("Adicionar "+g.name)},text={
        Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState())){
            Text("Classificações",fontWeight=FontWeight.Bold)
            statusColors.keys.forEach{k->
                Row(verticalAlignment=Alignment.CenterVertically){
                    Checkbox(k in status,{chosen->status=toggleClassification(status,k,chosen)})
                    Text(labels[k]?:k)
                }
            }
            Text("Minhas plataformas",fontWeight=FontWeight.Bold)
            (g.platforms+platforms).distinct().forEach{p->Row(verticalAlignment=Alignment.CenterVertically){Checkbox(p in platforms,{platforms=if(it)platforms+p else platforms-p});Text(p)}}
            Row(verticalAlignment=Alignment.CenterVertically){
                OutlinedTextField(extra,{extra=it.take(250)},Modifier.weight(1f),label={Text("Outra plataforma")},singleLine=true)
                TextButton(enabled=extra.trim().isNotBlank()&&extra.trim() !in platforms&&platforms.size<100,onClick={platforms=platforms+extra.trim();extra=""}){Text("Adicionar")}
            }
            if(finished){
                Text("Registro de conclusão",fontWeight=FontWeight.Bold)
                OutlinedTextField(date,{date=it.take(10)},label={Text("Data (AAAA-MM-DD ou AAAA)")},singleLine=true)
                OutlinedTextField(played,{played=it.take(250)},label={Text("Plataforma da conclusão")},singleLine=true)
            }
        }
    },confirmButton={Button(enabled=status.isNotEmpty()&&(!finished||validDate)&&platforms.size<=100,onClick={save(status,platforms,if(finished)Completion(date,"",played.trim()) else null)}){Text("Adicionar")}},dismissButton={TextButton(onClick=cancel){Text("Cancelar")}})
}
@Composable private fun IgdbConfigDialog(configured:Boolean,busy:Boolean,cancel:()->Unit,save:(String,String)->Unit,file:()->Unit,cloud:()->Unit,connected:Boolean,disconnect:()->Unit){
    val context=LocalContext.current
    var id by remember{mutableStateOf("")}
    var secret by remember{mutableStateOf("")}
    AlertDialog(onDismissRequest={if(!busy)cancel()},title={Text("Conectar IGDB")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Use as mesmas credenciais do PC. Elas serão criptografadas no celular.")
            OutlinedTextField(id,{id=it.take(128)},label={Text("Client ID")},singleLine=true,enabled=!busy)
            OutlinedTextField(secret,{secret=it.take(256)},label={Text("Client Secret")},singleLine=true,enabled=!busy,visualTransformation=androidx.compose.ui.text.input.PasswordVisualTransformation())
            Surface(color=MaterialTheme.colorScheme.errorContainer,shape=MaterialTheme.shapes.small){
                Text("Atenção: gerar um novo Client Secret para o mesmo Client ID invalida o anterior e pode interromper a sincronização. Reutilize as credenciais do PC ou atualize-as em todos os dispositivos.",modifier=Modifier.padding(10.dp),color=MaterialTheme.colorScheme.onErrorContainer,style=MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick={context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://dev.twitch.tv/console/apps")))},enabled=!busy){Text("Portal de desenvolvedores da Twitch")}
            HorizontalDivider()
            Text("Ou recupere as credenciais de um backup criptografado, usando a senha do backup.")
            OutlinedButton(onClick=cloud,enabled=connected&&!busy,modifier=Modifier.fillMaxWidth()){Text("Importar do OneDrive")}
            OutlinedButton(onClick=file,enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Importar arquivo de backup")}
            if(configured)TextButton(onClick=disconnect,enabled=!busy){Text("Desconectar IGDB")}
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    },confirmButton={Button(enabled=!busy&&id.isNotBlank()&&secret.isNotBlank(),onClick={save(id,secret)}){Text("Conectar")}},dismissButton={TextButton(enabled=!busy,onClick=cancel){Text("Cancelar")}})
}
@Composable private fun BackupPasswordDialog(busy:Boolean,cancel:()->Unit,save:(String)->Unit,error:String?){
    var password by remember{mutableStateOf("")}
    AlertDialog(onDismissRequest={if(!busy)cancel()},title={Text("Senha do backup")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Somente as credenciais IGDB serão recuperadas. Sua biblioteca não será substituída.")
            OutlinedTextField(password,{password=it.take(256)},label={Text("Senha")},singleLine=true,enabled=!busy,visualTransformation=androidx.compose.ui.text.input.PasswordVisualTransformation())
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
        }
    },confirmButton={Button(enabled=!busy&&password.length>=12,onClick={save(password)}){Text("Importar")}},dismissButton={TextButton(enabled=!busy,onClick=cancel){Text("Cancelar")}})
}
