// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

class MainActivity:FragmentActivity() {
    lateinit var model:AppState
    private val handler=Handler(Looper.getMainLooper())
    private data class Export(val bytes:ByteArray,val epoch:Long,val history:Boolean)
    private data class Input(val epoch:Long,val history:Boolean,val callback:(Uri)->Job,val cancel:()->Unit)
    private var pendingExport:Export?=null
    private var pendingInput:Input?=null
    private data class PhotoRequest(val epoch:Long,val privateGeneration:Long,val privateMode:Boolean)
    private var photoPending:PhotoRequest?=null
    private var tone:ToneGenerator?=null
    private var lastFeedback=0L
    private var imageJob:Job?=null
    private var pendingShared:Intent?=null
    private val exportLauncher=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){res->
        model.expireLock();val export=pendingExport;pendingExport=null;val uri=res.data?.data
        if(export!=null&&res.resultCode==Activity.RESULT_OK&&uri!=null&&uri.scheme=="content"&&export.epoch==model.sessionEpoch&&model.authoriseExternal()&&(!export.history||(model.historyEnabled&&model.authoriseHistory()))){lifecycleScope.launch{try{val ok=withContext(Dispatchers.IO){runCatching{contentResolver.openOutputStream(uri,"w")?.use{it.write(export.bytes);it.flush()}?:error("No output stream")}.isSuccess};model.message=if(ok)"File exported" else "Export failed; the destination may contain an incomplete file. Check or remove it using your file manager."}finally{export.bytes.fill(0);model.fileBusy=false}}}else {export?.bytes?.fill(0);model.fileBusy=false;if(export!=null&&res.resultCode==Activity.RESULT_OK)model.message="Export cancelled: session or authorisation changed"}
    }
    private val importLauncher=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->model.expireLock();val next=pendingInput;pendingInput=null;if(next!=null&&uri!=null&&uri.scheme=="content"&&next.epoch==model.sessionEpoch&&(!next.history||(model.historyEnabled&&model.authoriseHistory()&&model.authoriseExternal()))){runCatching{next.callback(uri).invokeOnCompletion{runOnUiThread{model.fileBusy=false}}}.onFailure{next.cancel();model.fileBusy=false;model.message="Could not start import"}}else{model.fileBusy=false;next?.cancel?.invoke();if(uri!=null)model.message="Import cancelled: session changed"}}
    private val photoLauncher=registerForActivityResult(ActivityResultContracts.PickVisualMedia()){uri->val accepted=photoPending;photoPending=null;model.fileBusy=false;model.expireLock();if(accepted!=null&&uri!=null&&model.tab==0&&accepted.privateGeneration==model.privateGeneration&&accepted.privateMode==model.privateMode&&(accepted.epoch==model.sessionEpoch||accepted.privateMode))scanImage(uri)else if(uri!=null)model.message="Photo import cancelled: session changed"}
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);protectScreen(true);model=AppState(applicationContext);WindowCompat.setDecorFitsSystemWindows(window,false);pendingShared=intent.takeIf{it.action==Intent.ACTION_SEND};applyBars();setContent{TorusApp(this,model)};lifecycleScope.launch{withContext(Dispatchers.IO){cacheDir.listFiles().orEmpty().filter{it.isFile&&it.name.startsWith("torus-render-")&&it.name.endsWith(".pdf")}.forEach{it.delete()}};model.loadInitial();consumeShare()}}
    override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent);pendingShared=intent.takeIf{it.action==Intent.ACTION_SEND};consumeShare()}
    override fun onResume(){super.onResume();if(::model.isInitialized){model.foreground=true;model.expireLock();applyBars();consumeShare()}}
    override fun onStop(){protectScreen(true);super.onStop();if(::model.isInitialized){model.backgrounded();if(model.privateMode){pendingShared=null;model.resetSession()};model.expireLock()}}
    override fun onDestroy(){imageJob?.cancel();pendingExport?.bytes?.fill(0);pendingInput?.cancel?.invoke();handler.removeCallbacksAndMessages(null);tone?.release();tone=null;if(::model.isInitialized)model.close();super.onDestroy()}
    override fun dispatchTouchEvent(event:android.view.MotionEvent):Boolean{if(::model.isInitialized&&event.action==android.view.MotionEvent.ACTION_DOWN)model.userActivity();return super.dispatchTouchEvent(event)}
    fun consumeShare(){if(!::model.isInitialized||!model.ready||(model.biometric=="Entire app"&&!model.appUnlocked))return;val i=pendingShared?:return;pendingShared=null;if(i.type?.startsWith("image/")==true){@Suppress("DEPRECATION") val uri=runCatching{i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)}.getOrNull();if(uri!=null&&uri.scheme=="content")scanImage(uri)}else if(i.type=="text/plain"){i.getStringExtra(Intent.EXTRA_TEXT)?.take(65536)?.takeIf{it.isNotBlank()}?.let{model.receive(listOf(Scan(it)),manual=true)}}}
    fun applyBars(){val c=WindowInsetsControllerCompat(window,window.decorView);c.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE;if(model.immersive)c.hide(WindowInsetsCompat.Type.systemBars())else c.show(WindowInsetsCompat.Type.systemBars())}
    fun protectScreen(yes:Boolean){if(yes)window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)}
    fun authenticate(onSuccess:()->Unit){val authenticators=BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL;if(BiometricManager.from(this).canAuthenticate(authenticators)!=BiometricManager.BIOMETRIC_SUCCESS){model.message="Set up fingerprint or a secure screen lock in Android first.";return};val prompt=BiometricPrompt(this,ContextCompat.getMainExecutor(this),object:BiometricPrompt.AuthenticationCallback(){override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){model.unlocked();onSuccess();consumeShare()};override fun onAuthenticationError(errorCode:Int,errString:CharSequence){model.message=errString.toString()}});prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("Unlock Torus QR Pro").setSubtitle("Your private data stays on this device").setAllowedAuthenticators(authenticators).build())}
    fun withHistoryAccess(action:()->Unit){model.expireLock();if(model.privateMode){model.message="History is unavailable in a private session";return};if(model.historyAccess())action()else authenticate(action)}
    fun pick(types:Array<String>,history:Boolean=false,onCancel:()->Unit={},callback:(Uri)->Job){model.expireLock();if(model.fileBusy||model.privateMode||(history&&(!model.authoriseHistory()||!model.authoriseExternal()))){onCancel();model.message="File import unavailable in this session or another file operation is active";return};model.fileBusy=true;pendingInput=Input(model.sessionEpoch,history,callback,onCancel);runCatching{importLauncher.launch(types)}.onFailure{pendingInput?.cancel?.invoke();pendingInput=null;model.fileBusy=false;model.message="No file picker is available"}}
    fun pickImage(){if(model.fileBusy||imageJob?.isActive==true){model.message="Wait for the current file operation";return};model.fileBusy=true;photoPending=PhotoRequest(model.sessionEpoch,model.privateGeneration,model.privateMode);runCatching{photoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))}.onFailure{photoPending=null;model.fileBusy=false;model.message="No image picker is available"}}
    fun scanImage(uri:Uri,rotation:Int=0,contrast:Float=1f){model.expireLock();if(model.biometric=="Entire app"&&!model.appUnlocked)return;if(imageJob?.isActive==true){model.message="Wait for the current image inspection";return};val retry=uri==model.imageUri&&model.imagePreview!=null;val request=++model.imageRequest;val epoch=model.sessionEpoch;val invert=model.invert;val precision=model.precision;model.imageBusy=true;model.tab=0;imageJob=lifecycleScope.launch{try{model.message="Inspecting image on this device…";val result=withContext(NonCancellable){withContext(Dispatchers.Default){runCatching{Decoder.fromUri(this@MainActivity,uri,invert,precision,rotation,contrast)}}};if(!isActive||request!=model.imageRequest||epoch!=model.sessionEpoch||model.tab!=0){result.getOrNull()?.preview?.recycle();return@launch};result.onSuccess{image->model.imageUri=uri;model.imagePreview=image.preview;model.imageScans=image.scans;model.imageRotation=rotation;model.imageContrast=contrast;if(!retry&&image.scans.isNotEmpty())feedback();model.receivePhoto(image.scans,retry);if(image.scans.size>1)model.tab=0}.onFailure{model.message="Could not read the selected image"}}finally{if(request==model.imageRequest)model.imageBusy=false}}}
    fun saveFile(name:String,mime:String,bytes:ByteArray,history:Boolean=false){if(model.fileBusy||!model.authoriseExternal()||(history&&(!model.historyEnabled||!model.authoriseHistory()))){bytes.fill(0);model.message="Export unavailable or another file operation is active";return};model.fileBusy=true;pendingExport=Export(bytes,model.sessionEpoch,history);runCatching{exportLauncher.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).setType(mime).addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,name))}.onFailure{pendingExport?.bytes?.fill(0);pendingExport=null;model.fileBusy=false;model.message="No file picker is available"}}
    fun readFile(uri:Uri,max:Int=32_100_000):ByteArray {require(uri.scheme=="content");return contentResolver.openInputStream(uri)?.use{ip->val out=ByteArrayOutputStream();val buffer=ByteArray(8192);var total=0;while(true){val n=ip.read(buffer);if(n<0)break;total+=n;require(total<=max){"File is too large"};out.write(buffer,0,n)};out.toByteArray()}?:error("Unable to read file")}
    fun copy(value:String,sensitive:Boolean){if(!model.authoriseExternal()){model.message="Clipboard is disabled in this mode";return};val marker="Torus QR ${UUID.randomUUID()}";val clip=ClipData.newPlainText(marker,value);if(sensitive)clip.description.extras=PersistableBundle().apply{putBoolean("android.content.extra.IS_SENSITIVE",true)};val cm=getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager;runCatching{cm.setPrimaryClip(clip)}.onFailure{model.message="Could not copy content";return};OwnedClipboard.track(applicationContext,marker,model.clipSeconds);model.message="Copied${if(model.clipSeconds>0)" · clearing when permitted" else ""}"}
    private fun clearOwnClipboard(){OwnedClipboard.clear(applicationContext)}
    override fun onWindowFocusChanged(hasFocus:Boolean){super.onWindowFocusChanged(hasFocus);if(hasFocus)clearOwnClipboard()}
    fun openScannedWebsite(id:String,url:String,highApproved:Boolean){val selected=model.selected;if(selected==null||selected.id!=id){model.message="The selected result changed; review it again";return};val report=model.report(selected);if(!report.actionAllowed||(url!=report.url&&url!=report.cleaned)||(report.sensitive&&model.hideSensitive)||(report.risk==Risk.HIGH&&!highApproved)){model.message="Review the exact destination and its warnings again";return};openWebsite(url)}
    fun openWebsite(url:String){if(!model.authoriseExternal()){model.message="External actions are disabled in this mode";return};val validated=model.inspector.inspect(Scan(url));if(!validated.actionAllowed||validated.url!=url){model.message="Only reviewed, valid web addresses can be opened";return};runCatching{startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))}.onFailure{model.message="No browser is available"}}
    fun openEmail(){if(!model.authoriseExternal()){model.message="External actions are disabled";return};runCatching{startActivity(Intent(Intent.ACTION_SENDTO,Uri.parse("mailto:hello@torusapps.com")))}.onFailure{model.message="No email app is available"}}
    fun feedback(){val now=android.os.SystemClock.elapsedRealtime();if(now-lastFeedback<180)return;lastFeedback=now;if(model.vibration)runCatching{getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(45,VibrationEffect.DEFAULT_AMPLITUDE))};if(model.sound)runCatching{val active=tone?:ToneGenerator(AudioManager.STREAM_MUSIC,35).also{tone=it};active.startTone(ToneGenerator.TONE_PROP_BEEP,90)}}
    fun hasCameraPermission()=ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED
    fun openPermissionSettings(){runCatching{startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName")))}.onFailure{model.message="Open Android Settings to manage camera permission"}}
}
