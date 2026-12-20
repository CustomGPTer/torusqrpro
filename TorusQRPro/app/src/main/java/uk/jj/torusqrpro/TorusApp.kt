// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.*

val Teal=Color(0xFF4EF3D1)
val Obsidian=Color(0xFF080E14)
val CardDark=Color(0xFF111C24)
val Gray=Color(0xFF99ACB5)
@Composable fun TorusApp(activity:MainActivity,m:AppState){
    val accent=when(m.theme){"Graphite & Amber"->Color(0xFFFFB74D);"Midnight & Silver"->Color(0xFF9DC5FF);"Light"->Color(0xFF006B60);else->Teal}
    val colors=if(m.theme=="Light") lightColorScheme(primary=accent,onPrimary=Color.White,background=Color(0xFFF2F7F7),surface=Color.White,onSurface=Color(0xFF152529),surfaceVariant=Color(0xFFDAE8E7),onSurfaceVariant=Color(0xFF475B61),outline=Color(0xFF9DB9B6)) else darkColorScheme(primary=accent,onPrimary=Color(0xFF071A1D),background=Obsidian,surface=CardDark,onSurface=Color(0xFFF0FAFC),surfaceVariant=Color(0xFF1D2D36),onSurfaceVariant=Gray,outline=Color(0xFF39515B),error=Color(0xFFFF7B85))
    MaterialTheme(colorScheme=colors){
        var intro by remember{mutableStateOf(true)};LaunchedEffect(Unit){delay(2000);intro=false}
        val snackbar=remember{SnackbarHostState()};LaunchedEffect(m.message){if(m.message.isNotEmpty()){val s=m.message;snackbar.showSnackbar(s,duration=SnackbarDuration.Short);if(m.message==s)m.message=""}}
        LaunchedEffect(m.biometric,m.lockMinutes){while(true){delay(1000);if(m.biometric!="Off")m.expireLock()}}
        LaunchedEffect(Unit){while(true){delay(60_000);m.refreshRetention()}}
        LaunchedEffect(m.tab){m.hideSensitive=true;if(m.tab==3)m.refreshRetention()}
        val sensitive=m.selected?.let{m.report(it).sensitive}==true
        val protected=!m.foreground||m.privateMode||m.secureMode||m.tab==3||m.tab==2||(m.tab==0&&m.imagePreview!=null)||(m.tab==1&&sensitive)||m.biometric=="Entire app"&&!m.appUnlocked
        SideEffect{if(protected)activity.protectScreen(true)}
        LaunchedEffect(protected){if(!protected){delay(220);activity.protectScreen(false)}else activity.protectScreen(true)}
        BackHandler(!intro&&(m.tab!=0||m.privateMode)){m.hideSensitive=true;if(m.privateMode)m.privateSession(false)else m.tab=0}
        Surface(Modifier.fillMaxSize(),color=colors.background){
            if(intro)SplashScreen(if(m.theme=="Light")Teal else accent,m.reducedMotion)
            else if(!m.ready){Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){TorusMark(Modifier.size(104.dp),accent,1f);Text("Preparing offline tools",style=MaterialTheme.typography.titleLarge);Text("Opening local data securely",style=MaterialTheme.typography.bodyMedium);Spacer(Modifier.height(22.dp));CircularProgressIndicator()}}
            else if(m.biometric=="Entire app"&&!m.appUnlocked){Column(Modifier.fillMaxSize().padding(28.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){TorusMark(Modifier.size(150.dp),accent,1f);Text("Torus QR Pro",style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold);Text("Protected by device authentication",color=colors.onSurfaceVariant);Spacer(Modifier.height(24.dp));Button(onClick={activity.authenticate{}},modifier=Modifier.fillMaxWidth()){Text("Unlock")};if(m.message.isNotEmpty())Text(m.message,color=colors.error)}}
            else Scaffold(modifier=Modifier.imePadding().displayCutoutPadding(),containerColor=colors.background,contentWindowInsets=WindowInsets(0,0,0,0),snackbarHost={SnackbarHost(snackbar)},bottomBar={Dock(m)}){padding->
                Column(Modifier.fillMaxSize().padding(padding).statusBarsPadding()){
                    Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically){TorusMark(Modifier.size(30.dp),accent,1f);Spacer(Modifier.width(8.dp));Text("TORUS",fontSize=14.sp,fontWeight=FontWeight.ExtraBold,letterSpacing=2.sp);Text(" QR PRO",fontSize=12.sp,color=accent,letterSpacing=1.5.sp,fontWeight=FontWeight.Bold);Spacer(Modifier.weight(1f));Text(if(m.privateMode)"PRIVATE SESSION" else if(m.secureMode)"SECURE MODE" else "ON DEVICE",fontSize=10.sp,fontWeight=FontWeight.SemiBold,color=accent)}
                    Text(if(m.privateMode)"No result storage, clipboard or exports" else "Privacy by design",Modifier.padding(horizontal=16.dp).padding(bottom=6.dp),fontSize=11.sp,color=colors.onSurfaceVariant)
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)){
                        val wide=maxWidth>=840.dp
                        if(wide&&m.tab==0){Row(Modifier.fillMaxSize()){Box(Modifier.weight(1f)){ScannerScreen(activity,m)};Box(Modifier.weight(1f).fillMaxHeight().padding(end=20.dp)){Column(Modifier.verticalScroll(rememberScrollState()).padding(top=8.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){TorusCard{Text("Live inspection",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);Text("Results appear in Analyse. Nothing opens or runs automatically.");m.selected?.let{Text(m.report(it).type,color=accent);Text(if(m.report(it).sensitive)"Sensitive content" else it.text.take(160))}};GuideCards()}}}}
                        else Box(Modifier.fillMaxSize(),contentAlignment=Alignment.TopCenter){Box(Modifier.widthIn(max=760.dp).fillMaxSize()){
                            AnimatedContent(targetState=m.tab,transitionSpec={fadeIn(tween(if(m.reducedMotion)0 else 160)) togetherWith fadeOut(tween(if(m.reducedMotion)0 else 100))},label="section"){tab->when(tab){0->ScannerScreen(activity,m);1->AnalyseScreen(activity,m);2->CreateScreen(activity,m);3->HistoryScreen(activity,m);4->SettingsScreen(activity,m)}}
                        }}
                    }
                }
            }
        }
    }
}
@Composable private fun Dock(m:AppState){
    val names=listOf("Scan","Analyse","Create","History","Settings");val color=MaterialTheme.colorScheme;val scale=androidx.compose.ui.platform.LocalDensity.current.fontScale;val dockHeight=(64+((scale-1f).coerceIn(0f,1f)*22)).dp;Surface(color=color.surface,shadowElevation=8.dp,modifier=Modifier.fillMaxWidth()){
        Column{HorizontalDivider(color=color.outline.copy(alpha=.6f));Row(Modifier.fillMaxWidth().navigationBarsPadding().height(dockHeight),horizontalArrangement=Arrangement.SpaceEvenly){names.forEachIndexed{i,name->val selected=m.tab==i;val tint=if(selected)color.primary else color.onSurfaceVariant;Column(Modifier.weight(1f).fillMaxHeight().selectable(selected=selected,role=Role.Tab,onClick={m.hideSensitive=true;m.tab=i}),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){Box(Modifier.width(32.dp).height(2.dp).background(if(selected)tint else Color.Transparent));Spacer(Modifier.height(5.dp));NavGlyph(i,tint,Modifier.size(22.dp));Spacer(Modifier.height(4.dp));Text(name,fontSize=10.sp,fontWeight=if(selected)FontWeight.Bold else FontWeight.Medium,color=tint,textAlign=TextAlign.Center,maxLines=2)}}}}
    }
}
@Composable fun TorusCard(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit){Surface(modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.surface,shape=RoundedCornerShape(18.dp),border=androidx.compose.foundation.BorderStroke(1.dp,MaterialTheme.colorScheme.outline.copy(alpha=.34f))){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp),content=content)}}
@Composable fun Pill(text:String,tint:Color,onClick:(()->Unit)?=null){Box(Modifier.then(if(onClick!=null)Modifier.defaultMinSize(minWidth=48.dp,minHeight=48.dp).clickable(role=Role.Button){onClick()}else Modifier).background(tint.copy(alpha=.11f),RoundedCornerShape(7.dp)).border(1.dp,tint.copy(alpha=.35f),RoundedCornerShape(7.dp)).padding(horizontal=10.dp,vertical=7.dp),contentAlignment=Alignment.Center){Text(text,color=tint,fontSize=10.sp,letterSpacing=.9.sp,fontWeight=FontWeight.Bold)}}
@Composable fun Choice(text:String,selected:Boolean,modifier:Modifier=Modifier,onClick:()->Unit){val c=MaterialTheme.colorScheme;Surface(modifier.heightIn(min=48.dp).selectable(selected=selected,role=Role.RadioButton,onClick=onClick),shape=RoundedCornerShape(9.dp),color=if(selected)c.primary.copy(alpha=.15f)else c.surface,border=androidx.compose.foundation.BorderStroke(1.dp,if(selected)c.primary else c.outline.copy(alpha=.4f))){Box(contentAlignment=Alignment.Center){Text(text,Modifier.padding(horizontal=10.dp,vertical=11.dp),textAlign=TextAlign.Center,fontSize=12.sp,fontWeight=FontWeight.SemiBold,color=if(selected)c.primary else c.onSurface)}}}
@Composable fun Header(title:String,subtitle:String){Text(title,style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold);Text(subtitle,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)}
@Composable fun Section(title:String){Text(title.uppercase(),fontSize=11.sp,letterSpacing=1.5.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary,modifier=Modifier.padding(top=6.dp))}
@Composable fun RiskBadge(risk:Risk){val c=riskColor(risk);Pill(risk.title.uppercase(),c)}
@Composable fun riskColor(risk:Risk)=if(MaterialTheme.colorScheme.surface.luminance()>.5f)when(risk){Risk.CLEAR->Color(0xFF00583D);Risk.CAUTION->Color(0xFF724600);Risk.HIGH->Color(0xFF9C1530);Risk.UNKNOWN->Color(0xFF3B4B54)}else when(risk){Risk.CLEAR->Color(0xFF32CDA1);Risk.CAUTION->Color(0xFFFFC363);Risk.HIGH->Color(0xFFFF747F);Risk.UNKNOWN->Color(0xFF9EADB6)}
@Composable fun TorusMark(modifier:Modifier,accent:Color,progress:Float,onDark:Boolean=false){val finder=if(onDark||MaterialTheme.colorScheme.surface.luminance()<.5f)Color.White else Color(0xFF153B3A);Canvas(modifier){val centre=Offset(size.width/2,size.height/2);val r=minOf(size.width,size.height)*.37f;val thick=r*.29f;val rect=Offset(centre.x-r,centre.y-r);val wh=Size(2*r,2*r);for(i in 0..5){drawCircle(accent.copy(alpha=.025f*(6-i)),r+thick*.6f+i*2f,centre,style=Stroke(thick+i*2f))};drawCircle(Color(0xFF1B3B40),r,centre,style=Stroke(thick));drawArc(brush=Brush.sweepGradient(listOf(Color(0xFF143D47),accent,Color(0xFFE4FFFA),accent,Color(0xFF143D47)),centre),startAngle=-90f,sweepAngle=360f*progress,useCenter=false,topLeft=rect,size=wh,style=Stroke(thick,cap=StrokeCap.Round));val unit=r*.21f;val start=centre-Offset(unit*3.5f,unit*3.5f);fun module(x:Int,y:Int,c:Color){drawRect(c,Offset(start.x+x*unit,start.y+y*unit),Size(unit*.92f,unit*.92f))};val points=listOf(0 to 0,4 to 0,0 to 4);points.forEach{(qx,qy)->for(x in 0..2)for(y in 0..2)if(x==0||x==2||y==0||y==2)module(qx+x,qy+y,finder.copy(alpha=progress))};listOf(3 to 3,4 to 4,6 to 4,3 to 5,5 to 5,6 to 6,4 to 6,6 to 2).forEach{(x,y)->module(x,y,accent.copy(alpha=progress))}}}
@Composable fun SplashScreen(accent:Color,reduced:Boolean){val anim=remember{Animatable(if(reduced)1f else 0f)};LaunchedEffect(Unit){if(!reduced)anim.animateTo(1f,tween(1600,easing=FastOutSlowInEasing))};val p=anim.value
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF102C33),Obsidian),radius=1000f)),contentAlignment=Alignment.Center){val compact=maxHeight<480.dp||androidx.compose.ui.platform.LocalDensity.current.fontScale>1.5f;Canvas(Modifier.fillMaxSize()){val centre=Offset(size.width/2,size.height*.43f);for(i in 0..30){val a=i*2.399963f+p*.45f;val distance=(45f+i*5f).dp.toPx()*(1.15f-.15f*p);val v=Offset(centre.x+cos(a)*distance,centre.y+sin(a)*distance);drawCircle(accent.copy(alpha=(.12f+.25f*(i%3))*p),1.2.dp.toPx(),v)};for(i in 1..4){drawCircle(accent.copy(alpha=.055f),i*52.dp.toPx(),centre,style=Stroke(1f))}}
        Column(horizontalAlignment=Alignment.CenterHorizontally){TorusMark(Modifier.size(if(compact)88.dp else 180.dp),accent,p,true);Spacer(Modifier.height(if(compact)8.dp else 20.dp));Text("TORUS",fontSize=if(compact)24.sp else 36.sp,fontWeight=FontWeight.ExtraBold,letterSpacing=6.sp,color=Color.White.copy(alpha=p));Text("QR PRO",fontSize=if(compact)16.sp else 20.sp,fontWeight=FontWeight.Bold,letterSpacing=6.sp,color=accent.copy(alpha=p));Spacer(Modifier.height(10.dp));Text("Privacy by design",fontSize=13.sp,letterSpacing=1.sp,color=Color(0xFFB7DDDB).copy(alpha=p));Spacer(Modifier.height(12.dp));LinearProgressIndicator(progress={p},modifier=Modifier.width(90.dp).height(2.dp),color=accent,trackColor=Color(0xFF21373B))}
        if(!compact)Text("SCAN  ·  INSPECT  ·  CREATE",Modifier.align(Alignment.BottomCenter).padding(34.dp),fontSize=10.sp,letterSpacing=2.sp,color=Color(0xFF95B6BB))}
}
@Composable private fun NavGlyph(index:Int,tint:Color,modifier:Modifier){Canvas(modifier){val w=size.width;val h=size.height;val s=1.7.dp.toPx();fun line(a:Float,b:Float,c:Float,d:Float){drawLine(tint,Offset(w*a,h*b),Offset(w*c,h*d),s,StrokeCap.Round)};when(index){0->{for((x,y) in listOf(.08f to .08f,.92f to .08f,.08f to .92f,.92f to .92f)){val sx=if(x<.5f)1 else -1;val sy=if(y<.5f)1 else -1;line(x,y,x+sx*.27f,y);line(x,y,x,y+sy*.27f)};line(.22f,.5f,.78f,.5f)};1->{drawCircle(tint,w*.31f,Offset(w*.4f,h*.39f),style=Stroke(s));line(.65f,.64f,.9f,.89f);line(.28f,.4f,.37f,.49f);line(.37f,.49f,.52f,.28f)};2->{listOf(.08f to .08f,.62f to .08f,.08f to .62f).forEach{(x,y)->drawRect(tint,Offset(w*x,h*y),Size(w*.3f,h*.3f),style=Stroke(s))};line(.57f,.73f,.92f,.73f);line(.745f,.56f,.745f,.91f)};3->{drawCircle(tint,w*.41f,Offset(w*.5f,h*.5f),style=Stroke(s));line(.5f,.5f,.5f,.23f);line(.5f,.5f,.72f,.62f)};else->{drawCircle(tint,w*.2f,Offset(w*.5f,h*.5f),style=Stroke(s));drawCircle(tint,w*.34f,Offset(w*.5f,h*.5f),style=Stroke(s));for(i in 0..7){val a=i*PI/4;line((.5+.34*cos(a)).toFloat(),(.5+.34*sin(a)).toFloat(),(.5+.46*cos(a)).toFloat(),(.5+.46*sin(a)).toFloat())}}}}}

fun csvExport(items:List<Scan>,m:AppState):ByteArray {fun cell(v:String):String{val safe=if(v.firstOrNull() in listOf('=','+','-','@','\t','\r','\n'))"'$v"else v;return "\"${safe.replace("\"","\"\"")}\""};return ("time,format,type,risk,content\r\n"+items.joinToString("\r\n"){s->val r=m.report(s);listOf(java.time.Instant.ofEpochMilli(s.timestamp).toString(),s.format,r.type,r.risk.title,if(r.sensitive)"[sensitive content omitted]"else s.text).joinToString(","){cell(it)}}).toByteArray(Charsets.UTF_8)}
fun textExport(items:List<Scan>,m:AppState)=items.joinToString("\n\n"){s->val r=m.report(s);"${s.format} · ${r.type}\n${r.risk.title}\n${if(r.sensitive)"[sensitive content omitted]"else s.text}"}.toByteArray(Charsets.UTF_8)
