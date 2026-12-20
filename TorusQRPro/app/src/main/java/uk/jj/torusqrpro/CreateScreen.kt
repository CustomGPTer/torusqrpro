// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@Composable fun DropdownChoice(title:String,value:String,options:List<String>,onSelect:(String)->Unit){var open by remember{mutableStateOf(false)};Box(Modifier.fillMaxWidth()){OutlinedButton(onClick={open=true},modifier=Modifier.fillMaxWidth()){Text("$title: $value",Modifier.weight(1f));Text("▾")};DropdownMenu(expanded=open,onDismissRequest={open=false}){options.forEach{item->DropdownMenuItem(text={Text(item)},onClick={open=false;onSelect(item)})}}}}
@Composable fun Input(label:String,value:String,change:(String)->Unit,secret:Boolean=false,multi:Boolean=false){val limit=if(multi)50000 else 8192;var exceeded by remember{mutableStateOf(false)};OutlinedTextField(value,{exceeded=it.length>limit;if(!exceeded)change(it)},modifier=Modifier.fillMaxWidth(),label={Text(label)},singleLine=!multi,minLines=if(multi)3 else 1,maxLines=if(multi)8 else 1,visualTransformation=if(secret)PasswordVisualTransformation()else VisualTransformation.None,keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=if(secret)androidx.compose.ui.text.input.KeyboardType.Password else androidx.compose.ui.text.input.KeyboardType.Text,autoCorrectEnabled=false),isError=exceeded,supportingText=if(exceeded){{Text("Input exceeds the supported character limit ($limit). No content was truncated.")}}else null)}

@Composable fun CreateScreen(activity:MainActivity,m:AppState){
    val scope=rememberCoroutineScope();val kinds=listOf("Website","Plain text","Wi-Fi","Contact","Email","Telephone","Location","Barcode","Batch")
    var kind by remember{mutableStateOf("Website")};var a by remember{mutableStateOf("")};var b by remember{mutableStateOf("")};var c by remember{mutableStateOf("")};var d by remember{mutableStateOf("")};var given by remember{mutableStateOf("")};var family by remember{mutableStateOf("")};var csvMode by remember{mutableStateOf(false)}
    var wifi by remember{mutableStateOf("WPA")};var hidden by remember{mutableStateOf(false)};var ecc by remember{mutableStateOf(m.prefs.getString("template-ecc","M")!!)}
    var foreground by remember{mutableStateOf(m.prefs.getString("template-fg","#081218")!!)};var background by remember{mutableStateOf(m.prefs.getString("template-bg","#FFFFFF")!!)}
    var format by remember{mutableStateOf(runCatching{BarcodeFormat.valueOf(m.prefs.getString("template-format","QR_CODE")!!)}.getOrDefault(BarcodeFormat.QR_CODE))}
    var results by remember{mutableStateOf<List<Generated>>(emptyList())};var selected by remember{mutableIntStateOf(0)};var busy by remember{mutableStateOf(false)};var error by remember{mutableStateOf("")};var advanced by remember{mutableStateOf(false)}
    var verifiedKey by remember{mutableStateOf<List<String>?>(null)}
    val formKey=listOf(kind,a,b,c,d,given,family,wifi,hidden.toString(),ecc,foreground,background,format.name,csvMode.toString(),m.sessionEpoch.toString())
    val latestForm by rememberUpdatedState(formKey)
    var exportJob by remember{mutableStateOf<Job?>(null)}
    var exporting by remember{mutableStateOf(false)}
    fun launchExport(name:String,mime:String,work:((()->Unit))->ByteArray){
        if(exporting||m.fileBusy||!m.authoriseExternal())return
        val key=formKey;val epoch=m.sessionEpoch;exporting=true
        exportJob=scope.launch{try{val bytes=withContext(Dispatchers.Default){val check={ensureActive()};work(check)};if(latestForm==key&&m.sessionEpoch==epoch&&m.tab==2)activity.saveFile(name,mime,bytes)else{bytes.fill(0);m.message="Inputs changed; export cancelled"}}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){m.message=e.message?.take(160)?:"Export failed verification"}finally{exporting=false;exportJob=null}}
    }
    LaunchedEffect(formKey){if(verifiedKey!=formKey){results=emptyList();selected=0;verifiedKey=null}}
    fun reset(){a="";b="";c="";d="";given="";family="";csvMode=false;results=emptyList();selected=0;error=""}
    LaunchedEffect(m.sessionEpoch){if(m.privateMode)reset()}
    fun parseColor(v:String):Int{require(v.matches(Regex("#[0-9a-fA-F]{6}"))){"Use six-digit HEX colours, e.g. #081218"};return AndroidColor.parseColor(v)}
    val contrast=runCatching{Generator.contrast(parseColor(foreground),parseColor(background))}.getOrNull()
    fun payload():String = when(kind){
        "Website"->{val value=a.trim();val report=m.inspector.inspect(Scan(value));require((value.startsWith("http://",true)||value.startsWith("https://",true))&&report.actionAllowed){ "Enter a complete, unambiguous HTTP or HTTPS address" };value}
        "Wi-Fi"->Generator.wifiPayload(a,b,wifi,hidden)
        "Contact"->Generator.vCard(a,b,c,d,given,family)
        "Email"->ContentRules.email(a,b,c)
        "Telephone"->{require(a.matches(Regex("[+]?\\d[0-9 .()-]{3,30}"))){"Enter a telephone number"};"tel:${a.replace(" ","").replace("(","").replace(")","")}"}
        "Location"->{val lat=a.trim().toDoubleOrNull();val lon=b.trim().toDoubleOrNull();require(lat!=null&&lon!=null){"Enter latitude and longitude as decimal numbers, for example 51.5074 and -0.1278"};ContentRules.location(lat,lon,c)}
        else->a
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Header("Create","Build, verify and export professional codes.")
        TorusCard{DropdownChoice("Content",kind,kinds){kind=it;reset()};when(kind){"Website"->Input("Website address (https://…)",a,{a=it});"Plain text","Barcode"->Input("Content",a,{a=it},multi=kind=="Plain text");"Wi-Fi"->{Input("Network name (SSID)",a,{a=it});DropdownChoice("Security",wifi,listOf("WPA","WEP","nopass")){wifi=it};if(wifi!="nopass")Input("Password",b,{b=it},secret=true);Row(verticalAlignment=Alignment.CenterVertically){Text("Hidden network",Modifier.weight(1f));Switch(hidden,{hidden=it})}};"Contact"->{Input("Full name",a,{a=it});Input("Given name (optional)",given,{given=it});Input("Family name (optional)",family,{family=it});Input("Telephone",b,{b=it});Input("Email",c,{c=it});Input("Organisation",d,{d=it})};"Email"->{Input("Recipient",a,{a=it});Input("Subject",b,{b=it});Input("Message",c,{c=it},multi=true)};"Telephone"->Input("Telephone number",a,{a=it});"Location"->{Input("Latitude",a,{a=it});Input("Longitude",b,{b=it});Input("Label (optional)",c,{c=it})};"Batch"->{DropdownChoice("Batch input",if(csvMode)"One-column CSV"else "Plain lines",listOf("Plain lines","One-column CSV")){csvMode=it=="One-column CSV"};Input(if(csvMode)"One-column CSV (max 100)"else "One value per line (max 100)",a,{a=it},multi=true);OutlinedButton(onClick={activity.pick(arrayOf("text/*","application/csv","application/octet-stream")){uri->scope.launch{runCatching{withContext(Dispatchers.IO){activity.readFile(uri,500_000).toString(Charsets.UTF_8).also{require(it.length<=50000){"CSV exceeds input limit; no rows imported"};Generator.csvRows(it)}}}.onSuccess{a=it;csvMode=true;error=""}.onFailure{error=it.message?:"Could not import CSV"}}}},modifier=Modifier.fillMaxWidth()){Text("Import one-column CSV")}}}
            if(kind=="Barcode"||kind=="Batch")DropdownChoice("Format",format.name.replace('_',' '),Generator.formats.map{it.name.replace('_',' ')}){format=BarcodeFormat.valueOf(it.replace(' ','_'))}
            if(kind=="Batch"&&m.privateMode)Text("Private mode permits typed or pasted batch values. Document imports are disabled; imported photos remain available from Scan.",style=MaterialTheme.typography.bodySmall)
            if((kind=="Barcode"||kind=="Batch")&&format==BarcodeFormat.DATA_MATRIX)Text("International BMP text uses ECI. Emoji and supplementary characters are unsupported here; use QR or Aztec.",style=MaterialTheme.typography.bodySmall)
            if((kind=="Barcode"||kind=="Batch")&&format==BarcodeFormat.CODE_39)Text("Code 39: basic uppercase or extended ASCII for lowercase. Exact mode is selected from the content.",style=MaterialTheme.typography.bodySmall)
            Text("${a.length} characters · ${a.toByteArray(Charsets.UTF_8).size} UTF-8 bytes entered",color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodySmall);if(kind!="Batch"&&(kind!="Barcode"||format==BarcodeFormat.QR_CODE)){val cap=runCatching{Generator.qrCapacity(payload(),ecc)}.getOrNull();cap?.let{Text("Estimated QR capacity: ${it.first} / ${it.second} ${it.third}",style=MaterialTheme.typography.bodySmall,color=if(it.first>it.second)riskColor(Risk.HIGH)else MaterialTheme.colorScheme.onSurfaceVariant)}}
            OutlinedButton(onClick={advanced=!advanced},modifier=Modifier.fillMaxWidth()){Text(if(advanced)"Hide styling and templates" else "Styling and templates")}
            if(advanced){if(kind !in setOf("Barcode","Batch")||format==BarcodeFormat.QR_CODE){DropdownChoice("Error correction",ecc,listOf("L","M","Q","H")){ecc=it};Text("L ~7%, M ~15%, Q ~25%, H ~30% nominal codeword recovery. Higher correction increases density.",style=MaterialTheme.typography.bodySmall)}else Text("Error correction is determined by the selected barcode format.",style=MaterialTheme.typography.bodySmall);Input("Foreground HEX",foreground,{foreground=it.take(7)});Input("Background HEX",background,{background=it.take(7)});Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("#081218","#003C34","#182752","#000000").forEach{col->Button(onClick={foreground=col},modifier=Modifier.weight(1f),colors=ButtonDefaults.buttonColors(containerColor=Color(AndroidColor.parseColor(col)),contentColor=Color.White)){Text("●")}}};Text("Contrast: ${contrast?.let{String.format(java.util.Locale.UK,"%.2f:1",it)}?:"invalid colours"}",color=if((contrast?:0.0)>=4.5)riskColor(Risk.CLEAR)else riskColor(Risk.HIGH));OutlinedButton(enabled=!m.privateMode,onClick={m.put("template-fg",foreground);m.put("template-bg",background);m.put("template-ecc",ecc);m.put("template-format",format.name);m.message="Style template saved (no content stored)"}){Text("Save style template")}}
            if(error.isNotEmpty())Text(error,color=MaterialTheme.colorScheme.error)
            Button(enabled=!busy&&a.isNotBlank(),onClick={
                val requestKey=formKey;val epoch=m.sessionEpoch;val parsed=runCatching{val fg=parseColor(foreground);val bg=parseColor(background);val payloads=if(kind=="Batch")if(csvMode)Generator.csvRows(a)else Generator.plainRows(a)else listOf(payload());val fmt=if(kind=="Barcode"||kind=="Batch")format else BarcodeFormat.QR_CODE;require(payloads.isNotEmpty()){ "Enter at least one value" };GenerationInput(payloads.toList(),fmt,ecc,fg,bg)}
                parsed.onFailure{error=it.message?:"Invalid input"}
                parsed.onSuccess{input->busy=true;error="";results=emptyList();verifiedKey=null;selected=0;scope.launch{
                    val result=withContext(Dispatchers.Default){runCatching{input.payloads.mapIndexed{index,text->ensureActive();val code=Generator.create(text,input.format,input.ecc,input.foreground,input.background);require(code.verified()){ "Code ${index+1} did not pass round-trip verification. Adjust formatting or colours." };code}}}
                    if(latestForm==requestKey&&m.sessionEpoch==epoch){result.onSuccess{results=it;verifiedKey=requestKey}.onFailure{error=it.message?:"Could not generate code"}}else error="Inputs changed. Create and verify again."
                    busy=false
                }}
            },modifier=Modifier.fillMaxWidth()){Text(if(busy)"Creating and verifying…"else "Create & verify")};if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())}
        if(results.isNotEmpty()&&verifiedKey==formKey){
            val code=results[selected.coerceIn(results.indices)];val bmp=remember(code){code.bitmap(768)};DisposableEffect(bmp){onDispose{bmp.recycle()}}
            TorusCard{Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("Verification passed",color=riskColor(Risk.CLEAR),fontWeight=FontWeight.Bold);Text("${results.size} code${if(results.size==1)""else "s"} · ${code.format.name.replace('_',' ')}",style=MaterialTheme.typography.bodySmall)};Pill("VERIFIED",riskColor(Risk.CLEAR))}
                Box(Modifier.fillMaxWidth().background(Color(code.background),RoundedCornerShape(10.dp)).padding(12.dp),contentAlignment=Alignment.Center){Image(bmp.asImageBitmap(),contentDescription="Verified ${code.format.name} preview",modifier=Modifier.fillMaxWidth().height(280.dp))}
                if(results.size>1)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){OutlinedButton(onClick={selected=(selected-1).coerceAtLeast(0)},enabled=selected>0){Text("Previous")};Text("${selected+1} / ${results.size}");OutlinedButton(onClick={selected=(selected+1).coerceAtMost(results.lastIndex)},enabled=selected<results.lastIndex){Text("Next")}}
                Text("${code.matrix.width} × ${code.matrix.height} matrix · ${code.payload.toByteArray().size} bytes",style=MaterialTheme.typography.labelSmall)
                val enabled=m.externalAccess()&&verifiedKey==formKey&&!exporting&&!m.fileBusy
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(enabled=enabled,onClick={launchExport("torus-code.png","image/png"){code.png(2048)}},modifier=Modifier.weight(1f)){Text("High-res PNG")};OutlinedButton(enabled=enabled,onClick={launchExport("torus-code.svg","image/svg+xml"){code.svg()}},modifier=Modifier.weight(1f)){Text("SVG")}}
                OutlinedButton(enabled=enabled,onClick={val snapshot=results.toList();launchExport("torus-code-sheet.pdf","application/pdf"){check->Generator.verifiedPdf(snapshot,activity.cacheDir,check)}},modifier=Modifier.fillMaxWidth()){Text("Verified printable PDF")}
                if(results.size>1)OutlinedButton(enabled=enabled,onClick={val snapshot=results.toList();launchExport("torus-codes.zip","application/zip"){check->Generator.batchZip(snapshot,check)}},modifier=Modifier.fillMaxWidth()){Text("Export all as PNG ZIP")}
                if(exporting){LinearProgressIndicator(Modifier.fillMaxWidth());Text("Rendering and verifying export locally…",style=MaterialTheme.typography.bodySmall);OutlinedButton(onClick={exportJob?.cancel()}){Text("Cancel export")}}
            }
        }
        TorusCard{Text("Every code is verified offline before export",fontWeight=FontWeight.Bold);Text("The preview is decoded locally and compared with the intended value. Use a high-contrast palette and keep margins clear when printing.",style=MaterialTheme.typography.bodySmall)}
        Spacer(Modifier.height(8.dp))
    }
}
private data class GenerationInput(val payloads:List<String>,val format:BarcodeFormat,val ecc:String,val foreground:Int,val background:Int)
