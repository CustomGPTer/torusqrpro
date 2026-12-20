// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AppState(val context:Context) {
    val prefs:SharedPreferences=context.getSharedPreferences("preferences",Context.MODE_PRIVATE)
    val threats=ThreatDatabase(context)
    private val suffixResult=runCatching{PublicSuffix(context.assets.open("public_suffix.tqps").use{it.readBytes()})}
    val suffix=suffixResult.getOrElse{PublicSuffix(emptySequence())}
    val inspector=Inspector(suffix,threatAvailable={suffixResult.isSuccess&&threats.snapshot!=null}){ threats.snapshot?.hashes?.matches(it,suffix.registrable(it)) == true }
    private val repository by lazy{VaultRepository.get(context)}
    private val vault get()=repository.vault
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private var observedRevision=-1L
    private var reloadRequired=true
    private data class ReportRevision(val snapshot:ThreatSnapshot?,val lists:Long,val date:java.time.LocalDate)
    private var reportRevision:ReportRevision?=null
    private var listRevision=0L
    private val reports=object:LinkedHashMap<Scan,Report>(128,.75f,true){override fun removeEldestEntry(eldest:MutableMap.MutableEntry<Scan,Report>?)=size>6000}
    var visibilityEpoch by mutableLongStateOf(0L)
    var foreground by mutableStateOf(false)
    var fileBusy by mutableStateOf(false)
    var ready by mutableStateOf(false)
    var message by mutableStateOf("")
    var tab by mutableIntStateOf(0)
    var selected by mutableStateOf<Scan?>(null)
    var compare by mutableStateOf<Scan?>(null)
    var batch by mutableStateOf(false)
    var session by mutableStateOf<List<Scan>>(emptyList())
    var imagePreview by mutableStateOf<android.graphics.Bitmap?>(null)
    var imageScans by mutableStateOf<List<Scan>>(emptyList())
    private val photoSeen=HashSet<String>()
    var imageUri by mutableStateOf<android.net.Uri?>(null)
    var imageRotation by mutableIntStateOf(0)
    var imageContrast by mutableFloatStateOf(1f)
    var imageBusy by mutableStateOf(false)
    var imageRequest by mutableLongStateOf(0L)
    var sessionEpoch by mutableLongStateOf(0L)
    var privateGeneration by mutableLongStateOf(0L);private set
    var history by mutableStateOf<List<Scan>>(emptyList())
    var historyBytes by mutableLongStateOf(0)
    var historyBusy by mutableStateOf(false)
    var hideSensitive by mutableStateOf(true)
    var privateMode by mutableStateOf(false)
    var theme by mutableStateOf(prefs.getString("theme","Obsidian & Teal")!!)
    var reducedMotion by mutableStateOf(prefs.getBoolean("reduced",false))
    var secureMode by mutableStateOf(prefs.getBoolean("secure",false))
    var historyEnabled by mutableStateOf(prefs.getBoolean("history",false))
    var historyDays by mutableIntStateOf(prefs.getInt("days",30))
    var biometric by mutableStateOf(prefs.getString("migrationProtection",null)?.let{pending->if(pending=="Entire app"||prefs.getString("biometric","Off")=="Entire app")"Entire app" else "History only"}?:prefs.getString("biometric","Off")!!)
    var lockMinutes by mutableIntStateOf(prefs.getInt("lock",1))
    var statsEnabled by mutableStateOf(prefs.getBoolean("stats",false))
    var count by mutableIntStateOf(prefs.getInt("scanCount",0))
    var cautionCount by mutableIntStateOf(prefs.getInt("warnCount",0))
    var highCount by mutableIntStateOf(prefs.getInt("highCount",0))
    var clearCount by mutableIntStateOf(prefs.getInt("clearCount",0))
    var unknownCount by mutableIntStateOf(prefs.getInt("unknownCount",(count-cautionCount-highCount-clearCount).coerceAtLeast(0)))
    var sound by mutableStateOf(prefs.getBoolean("sound",false))
    var vibration by mutableStateOf(prefs.getBoolean("vibrate",true))
    var invert by mutableStateOf(prefs.getBoolean("invert",true))
    var precision by mutableStateOf(prefs.getBoolean("precision",true))
    var immersive by mutableStateOf(prefs.getBoolean("immersive",true))
    var oneHanded by mutableStateOf(prefs.getBoolean("oneHand",true))
    var clipSeconds by mutableIntStateOf(prefs.getInt("clip",30))
    var blockList by mutableStateOf(prefs.getStringSet("blocked",emptySet())!!.toSet())
    var trustedList by mutableStateOf(prefs.getStringSet("trusted",emptySet())!!.toSet())
    var threatVersion by mutableIntStateOf(0)
    var threatImportBusy by mutableStateOf(false);private set
    var vaultUnlocked by mutableStateOf(false)
    var appUnlocked by mutableStateOf(false)
    var lastUnlocked by mutableLongStateOf(0L)
    private var authenticatedAt=0L
    internal var vaultProblem by mutableStateOf(VaultProblem.NONE);private set
    val vaultError get()=vaultProblem.detail
    val canReplaceVault get()=vaultProblem.replaceable
    var migrationPending by mutableStateOf(prefs.getString("migrationProtection",null));private set
    fun put(key:String,value:Boolean){prefs.edit().putBoolean(key,value).apply()}
    fun put(key:String,value:Int){prefs.edit().putInt(key,value).apply()}
    fun put(key:String,value:String){prefs.edit().putString(key,value).apply()}
    fun historyAccess()= !privateMode&&(biometric=="Off"||vaultUnlocked||appUnlocked)
    fun externalAccess()=!secureMode&&!privateMode&&(biometric!="Entire app"||appUnlocked)
    fun authoriseExternal():Boolean{expireLock();return externalAccess()}
    fun authoriseHistory():Boolean{expireLock();return historyAccess()}
    suspend fun loadInitial(){
        runCatching{withContext(Dispatchers.IO){threats.load()}}.onFailure{message="Local threat data unavailable"};threatVersion++
        repository.mutex.withLock{historyEnabled=prefs.getBoolean("history",false);migrationPending=prefs.getString("migrationProtection",null);if(migrationPending!=null)biometric=if(migrationPending=="Entire app"||prefs.getString("biometric","Off")=="Entire app")"Entire app" else "History only" else biometric=prefs.getString("biometric","Off")?:"Off";if(historyEnabled&&biometric=="Off")loadHistoryNow()}
        ready=true
    }
    fun report(s:Scan):Report {
        threatVersion;val revision=ReportRevision(threats.snapshot,listRevision,java.time.LocalDate.now())
        if(reportRevision!=revision){reports.clear();reportRevision=revision}
        reports[s]?.let{return it};val r=inspector.inspect(s,blockList,trustedList)
        val result=if(r.url!=null&&(threats.snapshot?.ageDays?:0)>30&&r.risk!=Risk.HIGH)r.copy(risk=Risk.CAUTION,findings=r.findings+Finding("Threat data may be stale","The local snapshot is over 30 days old. Update it before relying on its coverage.")) else r
        if(!privateMode&&!result.sensitive)reports[s]=result;return result
    }
    fun importThreat(epoch:Long,read:()->ByteArray):Job=scope.launch{threatImportBusy=true;try{val bytes=withContext(Dispatchers.IO){read()};try{if(epoch!=sessionEpoch||privateMode){message="Threat import cancelled: session changed";return@launch};val result=withContext(NonCancellable){withContext(Dispatchers.IO){runCatching{threats.import(bytes)}}};result.onSuccess{threatVersion++;reports.clear();message="Signed threat database imported"}.onFailure{message=it.message?.take(160)?:"Threat database rejected"}}finally{bytes.fill(0)}}catch(e:CancellationException){throw e}catch(e:Exception){message="Could not read the threat database"}finally{threatImportBusy=false}}
    fun importBackup(epoch:Long,replace:Boolean,pass:CharArray,read:()->ByteArray):Job=scope.launch{try{val records=withContext(Dispatchers.IO){val bytes=read();try{Vault.restore(bytes,pass)}finally{bytes.fill(0)}};if(epoch==sessionEpoch&&authoriseHistory()&&authoriseExternal())restoreRecords(records,replace,epoch)else message="Backup cancelled: session changed"}catch(e:CancellationException){throw e}catch(e:Exception){message="Backup could not be read, decrypted or validated"}finally{pass.fill('\u0000')}}
    private fun retained(list:List<Scan>,days:Int=historyDays):List<Scan> = HistoryPolicy.retain(list,days)
    fun currentHistory():List<Scan>{val cutoff=if(historyDays==0)0L else System.currentTimeMillis()-historyDays*86_400_000L;return history.filter{it.timestamp>=cutoff}}
    private suspend fun <T> durable(work:()->T):Result<T> = withContext(NonCancellable){withContext(Dispatchers.IO){try{runCatching(work)}finally{repository.revision.incrementAndGet()}}}
    private suspend fun loadHistoryNow(){
        if(!historyEnabled||!historyAccess())return;val epoch=sessionEpoch;val protected=biometric!="Off";val days=historyDays
        val result=durable{val records=vault.load();val keep=retained(records,days);try{if(keep.size!=records.size||vault.protectionMismatch(protected))vault.save(keep,protected)}catch(e:Exception){throw VaultMaintenanceException(e)};keep to vault.encryptedSize()}
        if(epoch!=sessionEpoch||!historyAccess())return
        result.onSuccess{history=it.first;historyBytes=it.second;reloadRequired=false;observedRevision=repository.revision.get();vaultProblem=VaultProblem.NONE}.onFailure{history=emptyList();historyBytes=0;reloadRequired=true;vaultProblem=VaultProblem.classify(it)}
    }
    private fun transaction(block:suspend ()->Unit){scope.launch{repository.mutex.withLock{historyBusy=true;try{expireLock();if((reloadRequired||observedRevision!=repository.revision.get())&&historyEnabled&&historyAccess())loadHistoryNow();ensureActive();block()}finally{historyBusy=false}}}}
    fun loadHistory(){transaction{loadHistoryNow()}}
    fun changeHistory(enabled:Boolean){transaction{
        if(!historyAccess()){message="Unlock the encrypted history first";return@transaction}
        if(enabled){historyEnabled=true;put("history",true);loadHistoryNow();return@transaction}
        val result=durable{vault.clear()}
        result.onSuccess{historyEnabled=false;put("history",false);history=emptyList();historyBytes=0;vaultProblem=VaultProblem.NONE;observedRevision=repository.revision.get();message=if(it)"Encrypted history disabled and erased" else "Records erased; Android key cleanup incomplete. Retry erase in Settings."}.onFailure{reloadRequired=true;message="Could not erase history; retry before proceeding"}
    }}
    fun changeBiometric(value:String){transaction{
        if(!historyAccess()||!appUnlocked){message="Authenticate before changing protection";return@transaction}
        val previous=biometric
        if(!withContext(Dispatchers.IO){prefs.edit().putString("migrationProtection",value).commit()}){message="Could not prepare protection change";return@transaction};migrationPending=value
        val result=durable{if(historyEnabled)vault.migrate(value!="Off");require(prefs.edit().putString("biometric",value).remove("migrationProtection").commit()){ "Could not finalise protection" }}
        if(result.isSuccess){migrationPending=null;biometric=value;if(value=="Off"){appUnlocked=false;vaultUnlocked=false};message="Protection updated";reloadRequired=true;loadHistoryNow()}else {biometric=if(previous=="Entire app"||value=="Entire app")"Entire app" else "History only";reloadRequired=true;message="Protection change pending. Authenticate and retry; history retained."}
    }}
    fun retention(days:Int){transaction{
        if(!historyAccess()){message="Unlock history before changing retention";return@transaction};if(!historyEnabled){historyDays=days;put("days",days);return@transaction}
        val keep=retained(history,days);if(commit(keep,"Retention updated",prepared=true)){historyDays=days;put("days",days)}
    }}
    fun refreshRetention(){if(historyEnabled&&historyAccess()&&!historyBusy&&vaultError.isEmpty()&&retained(history).size!=history.size)transaction{if(historyAccess())commit(retained(history),"")}}
    fun clearHistory(){transaction{
        if(!historyAccess()){message="Unlock history before erasing records";return@transaction}
        durable{vault.clear()}.onSuccess{history=emptyList();historyBytes=0;reloadRequired=false;observedRevision=repository.revision.get();vaultProblem=VaultProblem.NONE;message=if(it)"History erased" else "Records erased; Android key cleanup incomplete. Retry erase."}.onFailure{reloadRequired=true;message="Could not erase history"}
    }}
    private suspend fun commit(list:List<Scan>,success:String,recovery:Boolean=false,prepared:Boolean=false):Boolean {
        if(!historyEnabled||!historyAccess()){message="History is unavailable or locked";return false}
        if(vaultError.isNotEmpty()&&(!recovery||!canReplaceVault)){message=vaultError;return false};val epoch=sessionEpoch;val keep=if(prepared)list else retained(list);val protected=biometric!="Off"
        if(recovery&&keep.isEmpty()){message="No retained replacement records; existing vault preserved";return false}
        val result=durable{if(recovery)vault.recover(keep,protected)else vault.save(keep,protected);vault.encryptedSize()}
        if(result.isSuccess){reloadRequired=epoch!=sessionEpoch||!historyAccess();if(!reloadRequired){history=keep;historyBytes=result.getOrThrow();vaultProblem=VaultProblem.NONE;observedRevision=repository.revision.get();if(success.isNotEmpty())message=success};return true}
        message=if(result.exceptionOrNull()?.message=="History capacity exceeded")"History has reached its encrypted size limit. Export and delete old records before saving." else "Could not save encrypted history";return false
    }
    fun updateRecord(id:String,change:(Scan)->Scan){val epoch=sessionEpoch;transaction{if(epoch==sessionEpoch)commit(history.map{if(it.id==id)change(it)else it},"Record updated")else message="Session changed; update cancelled"}}
    fun deleteRecord(id:String){val epoch=sessionEpoch;transaction{if(epoch==sessionEpoch)commit(history.filter{it.id!=id},"Record deleted")else message="Session changed; deletion cancelled"}}
    fun restoreRecords(items:List<Scan>,replaceDamaged:Boolean,epoch:Long){transaction{
        if(epoch!=sessionEpoch||!historyAccess()||!externalAccess()){message="Backup import cancelled: session changed";return@transaction}
        val safe=items.filter{val r=report(it);!r.sensitive||r.type in setOf("Plain text","Barcode data")}
        if(vaultError.isNotEmpty()&&(!replaceDamaged||!canReplaceVault)){message="Retry opening the vault or explicitly confirm verified recovery when available";return@transaction}
        val replacing=replaceDamaged&&canReplaceVault;val result=HistoryPolicy.merge(if(replacing)emptyList()else history,safe,items.size,historyDays)
        val counts="${result.excluded} excluded · ${result.duplicates} duplicates · ${result.expired} expired · ${result.capacity} capacity removals"
        if(result.added==0){message="No records imported · $counts. Existing vault retained.";return@transaction}
        commit(result.records,"${result.added} imported · $counts",replacing,prepared=true)
    }}
    fun save(items:List<Scan>,reviewedText:Boolean=false){val token=sessionEpoch;transaction{
        if(token!=sessionEpoch||!historyAccess()||!historyEnabled){message="History is disabled, private or locked";return@transaction}
        val safe=items.filter{val r=report(it);!r.sensitive||(reviewedText&&r.type in setOf("Plain text","Barcode data"))};if(safe.isEmpty()){message="Sensitive or unclassified results are not saved automatically";return@transaction}
        val result=HistoryPolicy.merge(history,safe,items.size,historyDays);commit(result.records,"${result.added} saved · ${result.duplicates} duplicates · ${result.excluded} excluded · ${result.expired} expired · ${result.capacity} capacity removals",prepared=true)
    }}
    fun receive(items:List<Scan>,manual:Boolean=false){
        if(items.isEmpty()){message="No QR code or barcode found";return};val unique=items.distinctBy{it.identity};val accepted=if(!manual&&(batch||unique.size>1))HistoryPolicy.admit(session,unique)else unique
        if(statsEnabled&&!privateMode){val relevant=accepted;val reports=relevant.map{report(it)};count+=relevant.size;cautionCount+=reports.count{it.risk==Risk.CAUTION};highCount+=reports.count{it.risk==Risk.HIGH};clearCount+=reports.count{it.risk==Risk.CLEAR};unknownCount+=reports.count{it.risk==Risk.UNKNOWN};prefs.edit().putInt("scanCount",count).putInt("warnCount",cautionCount).putInt("highCount",highCount).putInt("clearCount",clearCount).putInt("unknownCount",unknownCount).apply()}
        if(!manual&&(batch||unique.size>1)){session=session+accepted;if(!batch)select(unique.first());message=if(session.size==500)"Batch limit reached: 500 codes. Export or clear before continuing."else "${session.size} unique code${if(session.size==1)"" else "s"} in this session"}
        else{select(unique.first());if(historyEnabled&&historyAccess()&&!report(unique.first()).sensitive)save(unique)}
    }
    fun select(scan:Scan){selected=scan;hideSensitive=true;tab=1}
    fun privateSession(enabled:Boolean){privateMode=enabled;privateGeneration++;resetSession();tab=0;if(!enabled&&historyEnabled&&historyAccess())loadHistory()}
    fun receivePhoto(items:List<Scan>,retry:Boolean){if(!retry)photoSeen.clear();val fresh=items.filter{photoSeen.add(it.identity)};if(!retry)receive(items) else if(fresh.isNotEmpty())receive(fresh) else{message="Image re-analysed · ${items.size} code${if(items.size==1)"" else "s"} · no new results";if(items.size==1)select(items.first())}}
    fun clearImage(){imageRequest++;imageBusy=false;imagePreview=null;imageScans=emptyList();imageUri=null;imageRotation=0;imageContrast=1f;photoSeen.clear()}
    fun resetSession(){sessionEpoch++;reports.clear();session=emptyList();selected=null;compare=null;hideSensitive=true;clearImage();reloadRequired=true}
    fun backgrounded(){foreground=false;visibilityEpoch++;hideSensitive=true;reports.clear()}
    fun domainList(value:String,blocked:Boolean):Boolean {
        if(privateMode){message="Domain lists cannot be changed in a private session";return false}
        val source=value.lineSequence().map{it.trim()}.filter{it.isNotEmpty()}.toList();if(source.size>500){message="Maximum 500 domains";return false}
        val parsed=source.map{runCatching{PublicSuffix.ascii(it)}.getOrNull()?.takeIf{d->d.contains('.')&&d.length<=253}};if(parsed.any{it==null}){message="Enter valid domain names, one per line";return false}
        val domains=parsed.filterNotNull().toSet();if(blocked){blockList=domains;prefs.edit().putStringSet("blocked",domains).apply()}else{trustedList=domains;prefs.edit().putStringSet("trusted",domains).apply()};listRevision++;reports.clear();return true
    }
    fun userActivity(){expireLock();if(appUnlocked||vaultUnlocked)lastUnlocked=SystemClock.elapsedRealtime()}
    fun expireLock(){if(biometric=="Off"||(!appUnlocked&&!vaultUnlocked))return;val now=SystemClock.elapsedRealtime();if(now-lastUnlocked>=lockMinutes*60_000L||now-authenticatedAt>=29*60_000L){appUnlocked=false;vaultUnlocked=false;history=emptyList();resetSession()}}
    fun unlocked(){authenticatedAt=SystemClock.elapsedRealtime();lastUnlocked=authenticatedAt;vaultUnlocked=true;appUnlocked=true;loadHistory()}
    fun retryMigration(){migrationPending?.let{changeBiometric(it)}}
    fun resetStats(){count=0;cautionCount=0;highCount=0;clearCount=0;unknownCount=0;prefs.edit().remove("scanCount").remove("warnCount").remove("highCount").remove("clearCount").remove("unknownCount").apply()}
    fun close(){scope.cancel()}
}
