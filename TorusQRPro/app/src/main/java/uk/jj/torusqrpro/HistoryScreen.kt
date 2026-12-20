// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable fun HistoryScreen(activity:MainActivity,m:AppState){
    val scope=rememberCoroutineScope();var search by remember{mutableStateOf("")};var onlyFav by remember{mutableStateOf(false)};var limit by remember{mutableIntStateOf(50)};var edit by remember{mutableStateOf<Scan?>(null)};var category by remember{mutableStateOf("")};var delete by remember{mutableStateOf<Scan?>(null)};var clear by remember{mutableStateOf(false)};var backup by remember{mutableStateOf("")};var password by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)}
    val locked=m.biometric!="Off"&&!m.vaultUnlocked&&!m.appUnlocked
    LaunchedEffect(m.sessionEpoch,m.visibilityEpoch){edit=null;category="";delete=null;clear=false;backup="";password="";search=""}
    LaunchedEffect(m.historyEnabled,m.vaultUnlocked,m.appUnlocked){m.refreshRetention()}
    val visibleRecords=remember(m.history,m.historyDays){m.currentHistory()}
    val filtered=remember(visibleRecords,onlyFav,search){visibleRecords.filter{(!onlyFav||it.favourite)&&(search.isBlank()||it.text.contains(search,true)||it.format.contains(search,true)||it.category.contains(search,true))}}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Header("History","Your optional encrypted scan vault.")
        if(m.vaultError.isNotEmpty()&&!locked&&!m.privateMode)TorusCard{Text("Vault recovery",fontWeight=FontWeight.Bold);Text(m.vaultError);OutlinedButton(enabled=!m.historyBusy,onClick={if(m.vaultProblem==VaultProblem.AUTHENTICATION)activity.authenticate{m.loadHistory()}else activity.withHistoryAccess{m.loadHistory()}}){Text("Retry opening vault")}}
        if(m.historyEnabled&&!locked&&!m.privateMode){TorusCard{Text("Vault capacity",fontWeight=FontWeight.Bold);Text("${visibleRecords.size} / 5,000 records · ${String.format(java.util.Locale.UK,"%.1f",m.historyBytes/1_000_000.0)} / 31 MB on device",style=MaterialTheme.typography.bodySmall);LinearProgressIndicator(progress={maxOf(visibleRecords.size/5000f,m.historyBytes/31_000_000f).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth());if(m.historyBytes>27_000_000||visibleRecords.size>4500)Text("Approaching capacity. Back up or delete old records.",color=riskColor(Risk.CAUTION),style=MaterialTheme.typography.bodySmall)}}
        if(m.privateMode){TorusCard{Text("Private session",style=MaterialTheme.typography.titleLarge);Text("History cannot be accessed while incognito scanning is active.");Button(onClick={m.privateSession(false)}){Text("End private session")}}}
        else if(!m.historyEnabled){TorusCard{TorusMark(Modifier.size(90.dp),MaterialTheme.colorScheme.primary,1f);Text("History is disabled",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("No scan records are retained by default. If enabled, non-sensitive scan records are encrypted locally with a device-keystore-backed key.");Button(onClick={activity.withHistoryAccess{m.changeHistory(true)}},modifier=Modifier.fillMaxWidth()){Text("Enable encrypted history")}}}
        else if(locked){TorusCard{Text("History locked",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("Authenticate using your fingerprint or device credential to view saved scans.");Button(onClick={activity.authenticate{}},modifier=Modifier.fillMaxWidth()){Text("Unlock history")}}}
        else {TorusCard{Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("${visibleRecords.size} saved code${if(visibleRecords.size==1)"" else "s"}",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("${if(m.historyDays==0)"Unlimited"else "${m.historyDays}-day"} retention · encrypted",style=MaterialTheme.typography.bodySmall)};Pill("VAULT",MaterialTheme.colorScheme.primary)};Input("Search content, format or category",search,{search=it});Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Choice("All records",!onlyFav,Modifier.weight(1f)){onlyFav=false};Choice("Favourites",onlyFav,Modifier.weight(1f)){onlyFav=true}};if(m.historyBusy)LinearProgressIndicator(Modifier.fillMaxWidth());if(m.vaultError.isNotEmpty())Text(m.vaultError,color=MaterialTheme.colorScheme.error)}
            if(filtered.isNotEmpty())LazyColumn(Modifier.fillMaxWidth().heightIn(max=520.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){items(filtered,key={it.id}){item->val r=m.report(item);TorusCard{Row(Modifier.fillMaxWidth().clickable{m.select(item)},verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(r.type,fontWeight=FontWeight.Bold);Text(if(r.sensitive)"Sensitive or unclassified content"else item.text.take(180),maxLines=2,style=MaterialTheme.typography.bodyMedium);Text("${item.format.replace('_',' ')} · ${DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(item.timestamp))}",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant);if(item.category.isNotBlank())Text(item.category,color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelSmall)};TextButton(onClick={m.updateRecord(item.id){it.copy(favourite=!it.favourite)}}){Text(if(item.favourite)"★"else "☆",style=MaterialTheme.typography.titleLarge)}};RiskBadge(r.risk);Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){TextButton(onClick={edit=item;category=item.category}){Text("Category")};TextButton(onClick={delete=item}){Text("Delete")};TextButton(onClick={m.select(item)}){Text("Inspect")}}}}}
            if(filtered.isEmpty())TorusCard{Text("No matching records",fontWeight=FontWeight.Bold);Text("Scan new codes or alter the search filter.")}
            TorusCard{Text("Export & backup",fontWeight=FontWeight.Bold);val canExport=m.externalAccess()&&m.historyAccess()&&!m.historyBusy&&!m.fileBusy;Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(enabled=canExport&&filtered.isNotEmpty(),onClick={activity.saveFile("torus-history.csv","text/csv",csvExport(filtered,m),history=true)},modifier=Modifier.weight(1f)){Text("CSV")};OutlinedButton(enabled=canExport&&filtered.isNotEmpty(),onClick={activity.saveFile("torus-history.txt","text/plain",textExport(filtered,m),history=true)},modifier=Modifier.weight(1f)){Text("TXT")}};OutlinedButton(onClick={backup="Export";password=""},enabled=canExport&&m.history.isNotEmpty()&&!busy,modifier=Modifier.fillMaxWidth()){Text("Export encrypted backup")};OutlinedButton(onClick={backup="Restore";password=""},enabled=canExport&&!busy&&(m.vaultError.isEmpty()||m.canReplaceVault),modifier=Modifier.fillMaxWidth()){Text("Import encrypted backup")};OutlinedButton(onClick={clear=true},modifier=Modifier.fillMaxWidth()){Text("Clear history")}}
        }
        Spacer(Modifier.height(8.dp))
    }
    edit?.let{item->AlertDialog(onDismissRequest={edit=null},title={Text("Category")},text={Input("Category name",category,{category=it.take(80)})},confirmButton={TextButton(onClick={m.updateRecord(item.id){it.copy(category=category.trim())};edit=null}){Text("Save")}},dismissButton={TextButton(onClick={edit=null}){Text("Cancel")}})}
    delete?.let{item->AlertDialog(onDismissRequest={delete=null},title={Text("Delete this record?")},text={Text("This encrypted record will be removed from the device vault.")},confirmButton={TextButton(onClick={m.deleteRecord(item.id);delete=null}){Text("Delete")}},dismissButton={TextButton(onClick={delete=null}){Text("Cancel")}})}
    if(clear)AlertDialog(onDismissRequest={clear=false},title={Text("Erase encrypted history?")},text={Text("All saved records and the local encryption key will be removed. Existing exported files are not affected.")},confirmButton={TextButton(onClick={m.clearHistory();clear=false}){Text("Erase")}},dismissButton={TextButton(onClick={clear=false}){Text("Cancel")}})
    if(backup.isNotEmpty())AlertDialog(onDismissRequest={backup="";password=""},title={Text("$backup encrypted backup")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(if(backup=="Export")"Choose a passphrase of at least 12 characters. It is not stored."else if(m.canReplaceVault)"Your vault cannot be validated or its key is unavailable. Continuing explicitly authorises replacement only after the selected backup is verified. The current file is preserved if validation fails."else "Enter the original backup passphrase. Existing records will be merged.")
        OutlinedTextField(password,{password=it.take(256)},label={Text("Passphrase")},visualTransformation=PasswordVisualTransformation(),singleLine=true,keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Password,autoCorrectEnabled=false))
    }},confirmButton={TextButton(enabled=password.length>=12&&m.historyAccess()&&m.externalAccess(),onClick={
        val pass=password.toCharArray();val action=backup;val epoch=m.sessionEpoch;val damaged=m.canReplaceVault;backup="";password=""
        if(action=="Export"){busy=true;val records=m.currentHistory();scope.launch{val result=withContext(Dispatchers.Default){runCatching{Vault.backup(records,pass)}};result.onSuccess{if(epoch==m.sessionEpoch&&m.historyAccess()&&m.externalAccess())activity.saveFile("torus-history.tqbk","application/octet-stream",it,history=true)else{it.fill(0);m.message="Backup cancelled: session changed"}}.onFailure{m.message="Backup failed"};busy=false}}
        else activity.pick(arrayOf("application/octet-stream","*/*"),history=true,onCancel={pass.fill('\u0000')}){uri->m.importBackup(epoch,damaged,pass){activity.readFile(uri)}}



    }){Text("Continue")}},dismissButton={TextButton(onClick={backup="";password=""}){Text("Cancel")}})
}
