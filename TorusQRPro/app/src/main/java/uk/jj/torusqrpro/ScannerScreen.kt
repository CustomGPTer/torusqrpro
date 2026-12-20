// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import android.Manifest
import android.graphics.Rect
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@Composable fun ScannerScreen(activity:MainActivity,m:AppState) {
    var permission by remember{mutableStateOf(activity.hasCameraPermission())}
    val request=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){permission=it}
    val owner=LocalLifecycleOwner.current;DisposableEffect(owner){val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_RESUME)permission=activity.hasCameraPermission()};owner.lifecycle.addObserver(observer);onDispose{owner.lifecycle.removeObserver(observer)}}
    var front by remember{mutableStateOf(false)};var torch by remember{mutableStateOf(false)};var zoom by remember{mutableFloatStateOf(0f)};var area by remember{mutableFloatStateOf(.77f)}
    var contrast by remember(m.imageUri,m.imageRotation){mutableFloatStateOf(m.imageContrast)}
    var advanced by remember{mutableStateOf(false)};var cameraError by remember{mutableStateOf("")};var lastResult by remember{mutableLongStateOf(0L)};var hasTorch by remember{mutableStateOf(false)};var attempt by remember{mutableIntStateOf(0)};var batchSearch by remember{mutableStateOf("")}
    val accent=MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Column{Text("Scan",style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold);Text("Point your camera at any code",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)};Pill(if(m.privateMode)"PRIVATE" else "OFFLINE",if(m.privateMode)riskColor(Risk.CAUTION)else accent){m.privateSession(!m.privateMode)}}
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){Choice("Single",!m.batch,Modifier.weight(1f)){m.batch=false};Choice("Batch",m.batch,Modifier.weight(1f)){m.batch=true};Choice("Precision",m.precision,Modifier.weight(1f)){m.precision=!m.precision;m.put("precision",m.precision)}}
        Box(Modifier.fillMaxWidth().height(if(androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp<480)200.dp else if(m.oneHanded)300.dp else 380.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xff05090C),RoundedCornerShape(22.dp)).border(1.dp,accent.copy(alpha=.35f),RoundedCornerShape(22.dp))) {
            if(m.imagePreview!=null){ImportedPreview(m,accent)}
            else if(m.imageBusy){Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){CircularProgressIndicator(color=accent);Text("Inspecting image locally…",color=Color.White,modifier=Modifier.padding(12.dp))}}
            else if(permission){CameraViewport(activity,m,front,torch,zoom,area,attempt,Modifier.fillMaxSize().padding(1.dp),onError={cameraError=it},onTorchAvailable={hasTorch=it},onTorchFailed={torch=false},onZoomFailed={zoom=0f}){items->val unique=if(m.batch)items.filterNot{s->m.session.any{it.identity==s.identity}}.take((500-m.session.size).coerceAtLeast(0))else items;if(unique.isNotEmpty()){lastResult=System.currentTimeMillis();activity.feedback();m.receive(unique)}}}
            else Column(Modifier.fillMaxSize().padding(14.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){TorusMark(Modifier.size(if(androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp<480)42.dp else 65.dp),accent,1f);Text("Camera access is off",style=MaterialTheme.typography.titleMedium,color=Color.White);Text("Image import remains available offline.",color=Color(0xffA9BEC2),fontSize=12.sp);Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){TextButton(onClick={request.launch(Manifest.permission.CAMERA)}){Text("Enable camera")};TextButton(onClick={activity.openPermissionSettings()}){Text("Permissions")}}}
            if(m.imagePreview==null&&!m.imageBusy){if(permission&&cameraError.isEmpty())ScanReticle(Modifier.fillMaxSize(),area,accent,m.reducedMotion,lastResult)
                if(cameraError.isNotEmpty())Surface(color=Color(0xDD172329),modifier=Modifier.align(Alignment.Center).padding(10.dp),shape=RoundedCornerShape(12.dp)){Column(Modifier.padding(14.dp),horizontalAlignment=Alignment.CenterHorizontally){Text(cameraError,color=Color.White);TextButton(onClick={cameraError="";attempt++}){Text("Retry camera")}}}
                Row(Modifier.align(Alignment.TopStart).padding(12.dp),horizontalArrangement=Arrangement.spacedBy(7.dp)){Pill(if(front)"FRONT" else "REAR",Color.White){front=!front;torch=false;cameraError=""};if(hasTorch&&!(m.batch&&m.session.size>=500))Pill(if(torch)"TORCH ON" else "TORCH",Color.White){torch=!torch}}
                if(permission)Text("Align the code within the frame  ·  Tap to focus",Modifier.align(Alignment.BottomCenter).padding(10.dp).background(Color(0xAA071218),RoundedCornerShape(8.dp)).padding(8.dp),fontSize=11.sp,color=Color.White)}
            else if(m.imagePreview!=null)Text("${m.imageScans.size} code${if(m.imageScans.size==1)"" else "s"} found · Tap a highlighted code",Modifier.align(Alignment.BottomCenter).padding(10.dp).background(Color(0xCC071218),RoundedCornerShape(8.dp)).padding(8.dp),fontSize=11.sp,color=Color.White)
        }
        if(m.imageBusy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(m.batch&&m.session.size>=500)TorusCard{Text("Batch complete · 500 codes",fontWeight=FontWeight.Bold);Text("Scanning is paused. Save or export the session, then clear it to continue.");OutlinedButton(onClick={m.session=emptyList();batchSearch=""}){Text("Clear and resume")}}
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)){Button(enabled=!m.imageBusy,onClick={activity.pickImage()},modifier=Modifier.weight(1f)){Text("Import image")};OutlinedButton(onClick={if(m.imagePreview!=null){m.clearImage();contrast=1f}else advanced=!advanced},modifier=Modifier.weight(1f)){Text(if(m.imagePreview!=null)"Live camera"else if(advanced)"Hide controls" else "Camera controls")}}
        if(m.imagePreview!=null){TorusCard{Text("Image tools",fontWeight=FontWeight.Bold);Text("Rotation: ${m.imageRotation}°  ·  Contrast: ${(contrast*100).toInt()}%");Slider(contrast,{contrast=it},valueRange=.65f..2f,enabled=!m.imageBusy);Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(enabled=!m.imageBusy,onClick={m.imageUri?.let{activity.scanImage(it,(m.imageRotation+90)%360,contrast)}},modifier=Modifier.weight(1f)){Text("Rotate 90°")};OutlinedButton(enabled=!m.imageBusy,onClick={m.imageUri?.let{activity.scanImage(it,m.imageRotation,contrast)}},modifier=Modifier.weight(1f)){Text("Retry image")}};m.imageScans.forEachIndexed{i,s->TextButton(onClick={m.select(s)},modifier=Modifier.fillMaxWidth()){Text("${i+1} · ${s.format.replace('_',' ')} · ${m.report(s).type}")}}}}
        else if(advanced){TorusCard{Text("Zoom",fontWeight=FontWeight.SemiBold);Slider(value=zoom,onValueChange={zoom=it});Text("Scanning area · ${(area*100).toInt()}%");Slider(value=area,onValueChange={area=it},valueRange=.45f..1f);Text("For very small codes, use zoom and the precision mode. Use the torch only when necessary.",style=MaterialTheme.typography.bodySmall)}}
        if(m.session.isNotEmpty()) {TorusCard{Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("Batch session",fontWeight=FontWeight.Bold);Text("${m.session.size} / 500 unique codes · temporary memory",style=MaterialTheme.typography.bodySmall)};TextButton(onClick={m.session=emptyList();batchSearch=""}){Text("Clear")}};Input("Search batch",batchSearch,{batchSearch=it});val filtered=m.session.reversed().filter{batchSearch.isBlank()||it.format.contains(batchSearch,true)||(!m.report(it).sensitive&&it.text.contains(batchSearch,true))};Text("${filtered.size} matching results",style=MaterialTheme.typography.bodySmall);LazyColumn(Modifier.fillMaxWidth().heightIn(max=300.dp)){items(filtered,key={it.id}){s->HorizontalDivider();Row(Modifier.fillMaxWidth().clickable{m.select(s)}.padding(vertical=11.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(m.report(s).type,style=MaterialTheme.typography.titleSmall);Text(if(m.report(s).sensitive)"Sensitive content" else s.text.take(120),maxLines=1,style=MaterialTheme.typography.bodySmall)};Text("›",fontSize=22.sp)}}};Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={activity.withHistoryAccess{m.save(m.session)}},enabled=m.historyEnabled&&!m.privateMode&&!m.historyBusy,modifier=Modifier.weight(1f)){Text("Save batch")};OutlinedButton(onClick={activity.saveFile("torus-batch.csv","text/csv",csvExport(m.session,m))},enabled=m.externalAccess(),modifier=Modifier.weight(1f)){Text("Export CSV")}}}}
        TorusCard {Text("Private by default",fontWeight=FontWeight.Bold,color=accent);Text("No connections. No automatic opening. Every code is decoded on your device.",style=MaterialTheme.typography.bodySmall);Text("Imported screenshots and photos can contain multiple codes.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
        Spacer(Modifier.height(5.dp))
    }
}

@Composable private fun ImportedPreview(m:AppState,accent:Color){
    val bitmap=m.imagePreview?:return;val scans=m.imageScans;val photo=remember(bitmap){bitmap.asImageBitmap()}
    DisposableEffect(bitmap){onDispose{if(m.imagePreview!==bitmap&&!bitmap.isRecycled)bitmap.recycle()}}
    Box(Modifier.fillMaxSize()){
        Image(photo,"Imported image preview",Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
        Canvas(Modifier.fillMaxSize().pointerInput(bitmap,scans){detectTapGestures{p->val factor=minOf(size.width.toFloat()/bitmap.width,size.height.toFloat()/bitmap.height);val iw=bitmap.width*factor;val ih=bitmap.height*factor;val x=(p.x-(size.width-iw)/2)/iw;val y=(p.y-(size.height-ih)/2)/ih;scans.firstOrNull{s->if(s.corners.size!=8)false else{val xs=s.corners.filterIndexed{i,_->i%2==0};val ys=s.corners.filterIndexed{i,_->i%2==1};x>=xs.min()-.025f&&x<=xs.max()+.025f&&y>=ys.min()-.025f&&y<=ys.max()+.025f}}?.let{m.select(it)}}}){
            val factor=minOf(size.width/bitmap.width,size.height/bitmap.height);val iw=bitmap.width*factor;val ih=bitmap.height*factor;val x=(size.width-iw)/2;val y=(size.height-ih)/2
            scans.forEach{s->if(s.corners.size==8){val pts=s.corners.chunked(2).map{Offset(x+it[0]*iw,y+it[1]*ih)};for(i in pts.indices)drawLine(accent,pts[i],pts[(i+1)%pts.size],3.dp.toPx(),StrokeCap.Round);pts.forEach{drawCircle(Color.White,3.dp.toPx(),it)}}}
        }
    }
}

@Composable private fun CameraViewport(activity:MainActivity,m:AppState,front:Boolean,torch:Boolean,zoom:Float,area:Float,attempt:Int,modifier:Modifier,onError:(String)->Unit,onTorchAvailable:(Boolean)->Unit,onTorchFailed:()->Unit,onZoomFailed:()->Unit,onResults:(List<Scan>)->Unit){
    val previewView=remember{PreviewView(activity).apply{scaleType=PreviewView.ScaleType.FILL_CENTER;implementationMode=PreviewView.ImplementationMode.COMPATIBLE;contentDescription="Camera preview. Tap to focus.";isClickable=true}}
    var camera by remember{mutableStateOf<Camera?>(null)}
    val currentArea by rememberUpdatedState(area);val currentResults by rememberUpdatedState(onResults);val currError by rememberUpdatedState(onError)
    AndroidView(factory={previewView},modifier=modifier)
    val config=androidx.compose.ui.platform.LocalConfiguration.current
    val oneHanded=m.oneHanded
    var displayRotation by remember{mutableIntStateOf(previewView.display?.rotation?:android.view.Surface.ROTATION_0)}
    DisposableEffect(previewView){val displays=activity.getSystemService(android.hardware.display.DisplayManager::class.java);val listener=object:android.hardware.display.DisplayManager.DisplayListener{override fun onDisplayAdded(id:Int){};override fun onDisplayRemoved(id:Int){};override fun onDisplayChanged(id:Int){previewView.display?.let{displayRotation=it.rotation}}};displays.registerDisplayListener(listener,android.os.Handler(android.os.Looper.getMainLooper()));onDispose{displays.unregisterDisplayListener(listener)}}
    val paused=m.batch&&m.session.size>=500
    var layoutSize by remember{mutableStateOf(androidx.compose.ui.unit.IntSize.Zero)}
    DisposableEffect(previewView){val listener=android.view.View.OnLayoutChangeListener{_,left,top,right,bottom,_,_,_,_->layoutSize=androidx.compose.ui.unit.IntSize(right-left,bottom-top)};previewView.addOnLayoutChangeListener(listener);onDispose{previewView.removeOnLayoutChangeListener(listener)}}
    val latestZoom by rememberUpdatedState(zoom);val latestTorch by rememberUpdatedState(torch&&!paused)
    val epoch=m.sessionEpoch
    DisposableEffect(front,m.invert,m.precision,attempt,config.orientation,config.screenWidthDp,config.screenHeightDp,oneHanded,displayRotation,epoch,paused,layoutSize){
        val ended=java.util.concurrent.atomic.AtomicBoolean(false);val worker=Executors.newSingleThreadExecutor();var provider:ProcessCameraProvider?=null;var lastDecode=0L;var lastKey="";var lastFound=0L;val decoder=Decoder.reader(m.invert,m.precision,12)
        val f=ProcessCameraProvider.getInstance(activity)
        previewView.doOnLayout { f.addListener({if(!ended.get())runCatching {
            val p=f.get();provider=p;val selector=if(front)CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            if(!p.hasCamera(selector))error("This camera is unavailable")
            val rotation=previewView.display?.rotation?:android.view.Surface.ROTATION_0
            val preview=Preview.Builder().setTargetRotation(rotation).build().apply{setSurfaceProvider(previewView.surfaceProvider)}
            val analysis=ImageAnalysis.Builder().setTargetRotation(rotation).setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            analysis.setAnalyzer(worker){image->try{val now=android.os.SystemClock.elapsedRealtime();if(paused||now-lastDecode<125||ended.get())return@setAnalyzer;lastDecode=now;val a=currentArea;val base=image.cropRect;val w=(base.width()*a).toInt().coerceIn(2,base.width());val h=(base.height()*a).toInt().coerceIn(2,base.height());image.setCropRect(Rect(base.centerX()-w/2,base.centerY()-h/2,base.centerX()+w/2,base.centerY()+h/2));val scanned=Decoder.fromImage(decoder,image);if(scanned.isNotEmpty()){val key=scanned.joinToString("\u0000"){it.identity};if(key!=lastKey||now-lastFound>1600){lastKey=key;lastFound=now;activity.runOnUiThread{if(!ended.get()&&m.foreground&&m.tab==0&&m.sessionEpoch==epoch){m.expireLock();if(m.sessionEpoch==epoch)currentResults(scanned)}}}}}catch(_:Exception){activity.runOnUiThread{if(!ended.get())currError("Camera decoding interrupted. Retry or import an image.")}}finally{image.close()}}
            val viewport=previewView.viewPort?:error("Camera preview not laid out")
            val group=UseCaseGroup.Builder().setViewPort(viewport).addUseCase(preview).addUseCase(analysis).build()
            p.unbindAll();camera=p.bindToLifecycle(activity,selector,group);onTorchAvailable(camera?.cameraInfo?.hasFlashUnit()==true);currError("")
            var touch:Pair<Float,Float>?=null
            previewView.setOnClickListener{val position=touch?: (previewView.width/2f to previewView.height/2f);touch=null;val point=previewView.meteringPointFactory.createPoint(position.first,position.second);camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(point).setAutoCancelDuration(3,TimeUnit.SECONDS).build())?.let{result->result.addListener({if(!ended.get())m.message=runCatching{if(result.get().isFocusSuccessful)"Focus ready"else "Adjust distance or lighting"}.getOrDefault("Focus unavailable")},ContextCompat.getMainExecutor(activity))}}
            previewView.setOnTouchListener { view,event->if(event.action==MotionEvent.ACTION_UP){touch=event.x to event.y;view.performClick();true}else true }
        }.onFailure{currError("Camera unavailable. Try changing camera or importing an image.")}},ContextCompat.getMainExecutor(activity)) }
        onDispose{ended.set(true);provider?.unbindAll();camera=null;onTorchAvailable(false);previewView.setOnTouchListener(null);previewView.setOnClickListener(null);worker.shutdown()}
    }
    LaunchedEffect(camera,torch,paused){camera?.let{active->val wanted=torch&&!paused;if(active.cameraInfo.hasFlashUnit()){val f=active.cameraControl.enableTorch(wanted);f.addListener({runCatching{f.get()}.onFailure{e->if(camera===active&&latestTorch==wanted&&!supersededControl(e)){onTorchFailed();m.message="Torch unavailable"}}},ContextCompat.getMainExecutor(activity))}}}
    LaunchedEffect(camera,zoom){camera?.let{active->val wanted=zoom;val f=active.cameraControl.setLinearZoom(wanted);f.addListener({runCatching{f.get()}.onFailure{e->if(camera===active&&latestZoom==wanted&&!supersededControl(e)){onZoomFailed();m.message="Zoom unavailable"}}},ContextCompat.getMainExecutor(activity))}}
}
private fun supersededControl(e:Throwable)=generateSequence(e){it.cause}.take(10).any{it is java.util.concurrent.CancellationException||it is androidx.camera.core.CameraControl.OperationCanceledException}
@Composable private fun ScanReticle(modifier:Modifier,area:Float,accent:Color,reduced:Boolean,last:Long){
    val phase=if(reduced).5f else {val transition=rememberInfiniteTransition(label="scan");val line by transition.animateFloat(.05f,.95f,infiniteRepeatable(tween(1900,easing=LinearEasing),RepeatMode.Reverse),label="line");line};var flash by remember{mutableStateOf(false)};LaunchedEffect(last){if(last>0){flash=true;kotlinx.coroutines.delay(360);flash=false}}
    Canvas(modifier){val w=size.width*area;val h=size.height*area;val x=(size.width-w)/2;val y=(size.height-h)/2;val tint=if(flash)Color(0xff97FFE8)else accent
        val shade=Color(0x77000000);drawRect(shade,Offset.Zero,Size(size.width,y));drawRect(shade,Offset(0f,y+h),Size(size.width,size.height-y-h));drawRect(shade,Offset(0f,y),Size(x,h));drawRect(shade,Offset(x+w,y),Size(x,h));drawRect(tint.copy(alpha=.22f),Offset(x,y),Size(w,h),style=Stroke(1.5f));val c=30.dp.toPx();val stroke=3.5.dp.toPx();listOf(Offset(x,y),Offset(x+w,y),Offset(x,y+h),Offset(x+w,y+h)).forEachIndexed{i,p->val sx=if(i%2==0)1 else -1;val sy=if(i<2)1 else -1;drawLine(tint,p,Offset(p.x+sx*c,p.y),stroke,StrokeCap.Round);drawLine(tint,p,Offset(p.x,p.y+sy*c),stroke,StrokeCap.Round)};val yy=y+h*phase;drawRect(Brush.verticalGradient(listOf(Color.Transparent,tint.copy(alpha=.13f),Color.Transparent),yy-18.dp.toPx(),yy+18.dp.toPx()),Offset(x,yy-18.dp.toPx()),Size(w,36.dp.toPx()));drawLine(tint.copy(alpha=.8f),Offset(x,yy),Offset(x+w,yy),1.6.dp.toPx())}
}
