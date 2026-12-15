package fm.corus.android.ui.screens.live

import android.content.*
import android.graphics.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusColors
import androidx.core.content.FileProvider
import coil3.SingletonImageLoader
import coil3.request.*
import coil3.toBitmap
import fm.corus.android.R
import fm.corus.android.localization.CorusStrings as S
import fm.corus.android.ui.components.ProfileSharePayload
import fm.corus.android.ui.components.handoffProfileShare
import kotlinx.coroutines.*
import java.io.File

private val backgrounds=listOf("#383e50","#101d41","#4774ca","#251637")

internal fun renderShowPoster(context:Context,show:LiveFields,theme:Int,art:Bitmap?,portraits:List<Bitmap?>):Bitmap {
    val bitmap=Bitmap.createBitmap(1080,1920,Bitmap.Config.ARGB_8888)
    val canvas=Canvas(bitmap)
    canvas.scale(3f,3f)
    canvas.drawColor(Color.parseColor(backgrounds[theme]))
    val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        typeface=Typeface.create("sans-serif-black",Typeface.BOLD)
    }
    fun crop(src:Bitmap,x:Float,y:Float,w:Float,h:Float,r:Float) {
        val scale=maxOf(w/src.width,h/src.height)
        val rect=RectF(x,y,x+w,y+h)
        canvas.save()
        canvas.clipPath(Path().apply {addRoundRect(rect,r,r,Path.Direction.CW)})
        val dx=(w-src.width*scale)/2
        val dy=(h-src.height*scale)/2
        canvas.drawBitmap(src,null,RectF(x+dx,y+dy,x+w-dx,y+h-dy),paint)
        canvas.restore()
    }
    fun label(text:String,x:Float,y:Float,size:Float,width:Float=296f) {
        paint.color=Color.WHITE
        paint.textSize=size
        paint.textScaleX=minOf(1f,width/paint.measureText(text).coerceAtLeast(1f))
        canvas.drawText(text,x,y,paint)
        paint.textScaleX=1f
    }
    if(theme==0 && art!=null) {
        crop(Bitmap.createScaledBitmap(art,9,12,true),0f,0f,360f,640f,0f)
        canvas.drawColor(0x88000000.toInt())
    }
    paint.color=Color.WHITE
    canvas.drawBitmap(BitmapFactory.decodeResource(context.resources,R.drawable.show_wordmark),null,RectF(32f,64f,120f,88f),paint)
    if(art!=null)crop(art,32f,100f,296f,200f,16f)
    if(show.flag("talkShow")){
        paint.color=Color.rgb(22,119,236)
        canvas.drawRoundRect(218f,110f,318f,135f,13f,13f,paint)
        paint.textAlign=Paint.Align.CENTER
        label(context.getString(S.schedule_talk_show),268f,127f,12f,90f)
        paint.textAlign=Paint.Align.LEFT
    }
    if(art==null) canvas.translate(0f,-144f)
    label(context.getString(S.schedule_story_badge).uppercase(),32f,324f,11f)
    val title=show.text("title")
    paint.textSize=34f
    val cut=paint.breakText(title,true,296f,null)
    label(title.take(cut),32f,363f,34f)
    val y=if(cut<title.length)400f else 363f
    if(cut<title.length) label(title.drop(cut),32f,y,34f)
    label(show.date(),32f,y+29,18f)
    (listOfNotNull(show["host"].liveFields())+show.rows("djs")).take(4).forEachIndexed {i,person->
        val x=32f+(i%2)*151
        val top=y+46+(i/2)*39
        val avatar=portraits.getOrNull(i)
        if(avatar!=null)crop(avatar,x,top,30f,30f,15f)
        else {paint.color=0x44ffffff;canvas.drawCircle(x+15,top+15,15f,paint)}
        if(i==0)label(context.getString(S.schedule_story_hosted_by),x+37,top+9,10f,104f)
        label(LivePerson.parse(person).username,x+37,top+if(i==0)26 else 20,14f,106f)
    }
    return bitmap
}

@Composable
internal fun ShowPoster(show: LiveFields, viewPublished: (() -> Unit)? = null, close: () -> Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val link=show.text("shareURL")
    var theme by remember {mutableIntStateOf(0)}
    var poster by remember {mutableStateOf<Bitmap?>(null)}
    var failed by remember {mutableStateOf(false)}
    var copied by remember {mutableStateOf(false)}
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) {uri->
        if(uri!=null)scope.launch {
            failed=!withContext(Dispatchers.IO) {runCatching {
                context.contentResolver.openOutputStream(uri)?.use {poster?.compress(Bitmap.CompressFormat.PNG,100,it)}==true
            }.getOrDefault(false)}
        }
    }
    LaunchedEffect(show["revision"],theme) {
        poster=null
        poster=withContext(Dispatchers.IO) {
            suspend fun load(url:String?,size:Int):Bitmap? {
                if(url.isNullOrBlank())return null
                val request=ImageRequest.Builder(context).data(url).size(size).allowHardware(false).build()
                return (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
            }
            val art=load(show["imageURL"] as? String ?: (show["queueArtworkURLs"] as? List<*>)?.firstOrNull() as? String,1080)
            val portraits=(listOfNotNull(show["host"].liveFields())+show.rows("djs")).map {async{load(LivePerson.parse(it).avatar,120)}}.awaitAll()
            renderShowPoster(context,show,theme,art,portraits)
        }
    }
    fun copyLink() {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Corus",link))
        copied=true
    }
    LiveSheet(stringResource(S.schedule_share), close, large = true, showCloseButton = true) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally) {
            if (viewPublished != null) {
                LiveText("✓ " + stringResource(S.schedule_published), CorusFont.username)
                TextButton(viewPublished) {
                    LiveText(stringResource(S.schedule_view_show), CorusFont.captionMedium, CorusColors.Accent)
                }
            }
            poster?.let {Image(it.asImageBitmap(),show.text("title"),Modifier.width(202.dp).aspectRatio(9f/16f))}
            Row { backgrounds.forEachIndexed {i,color->
                IconButton({theme=i},Modifier.semantics {contentDescription=listOf("Frosted","Navy","Blue","After Hours")[i];selected=i==theme}) {
                    Box(Modifier.size(if(theme==i)36.dp else 28.dp).background(androidx.compose.ui.graphics.Color(Color.parseColor(color)),CircleShape))
                }
            } }
            TextButton({shareLiveLink(context,link)}){Text(stringResource(S.schedule_share))}
            TextButton(::copyLink){Text(stringResource(S.schedule_copy_link))}
            TextButton({save.launch("corus-show.png")},enabled=poster!=null){Text(stringResource(S.schedule_save_image))}
            Button({
                val bitmap=poster ?: return@Button
                scope.launch {
                    failed=!runCatching {
                        val file=withContext(Dispatchers.IO){
                            File.createTempFile("show_",".png",context.cacheDir).apply {outputStream().use {check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))}}
                        }
                        val uri=FileProvider.getUriForFile(context,context.packageName+".provider",file)
                        copyLink()
                        handoffProfileShare(context,ProfileSharePayload(uri,mime="image/png",format="png"),link,false)
                    }.getOrDefault(false)
                }
            },enabled=poster!=null){Text(stringResource(S.schedule_instagram))}
            if(copied)Text(stringResource(S.schedule_instagram_link_hint))
            if(failed)Text(stringResource(S.schedule_error))
        }
    }
}
