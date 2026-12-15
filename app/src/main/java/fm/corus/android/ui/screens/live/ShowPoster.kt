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
import androidx.compose.ui.graphics.toArgb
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
import fm.corus.android.ui.components.*
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import android.net.Uri
import android.provider.MediaStore.Images.Media
import android.os.Build
import androidx.compose.ui.graphics.Color as Ink
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlinx.coroutines.*
import java.io.File

internal fun renderShowPoster(context: Context, show: LiveFields, theme: LiveStoryTheme, art: Bitmap?, portraits: List<Bitmap?>): LiveStoryLayers {
    val backdrop = renderLiveStoryBackground(theme, art, true)
    val bitmap=Bitmap.createBitmap(1080,1920,Bitmap.Config.ARGB_8888)
    val canvas=Canvas(bitmap)
    canvas.scale(3f,3f)

    val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        typeface=nunitoPaint(context,14f,800,Color.WHITE).typeface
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
    fun label(text:String,x:Float,y:Float,size:Float,width:Float=296f,weight:Int=800) {
        paint.typeface=nunitoPaint(context,size,weight,Color.WHITE).typeface
        paint.color=Color.WHITE
        paint.textSize=size
        paint.textScaleX=minOf(1f,width/paint.measureText(text).coerceAtLeast(1f))
        canvas.drawText(text,x,y,paint)
        paint.textScaleX=1f
    }
    fun lines(text:String, size:Float, min:Float, y:Float, weight:Int):Float {
        val pen = android.text.TextPaint(nunitoPaint(context,size,weight,Color.WHITE))
        var layout:android.text.StaticLayout
        while(true) {
            layout=android.text.StaticLayout.Builder.obtain(text,0,text.length,pen,296)
                .setIncludePad(false).setMaxLines(2).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
            if(layout.getEllipsisCount(layout.lineCount-1)==0 || pen.textSize<=min)break
            pen.textSize=maxOf(min,pen.textSize-1)
        }
        canvas.save()
        canvas.translate(32f,y)
        layout.draw(canvas)
        canvas.restore()
        return y+layout.height
    }
    paint.color=Color.WHITE
    val logo=BitmapFactory.decodeResource(context.resources,R.drawable.show_wordmark)
    val width=minOf(88f,24f*logo.width/logo.height)
    val height=width*logo.height/logo.width
    canvas.drawBitmap(logo,null,RectF(76f-width/2,76f-height/2,76f+width/2,76f+height/2),paint)
    if(art!=null)crop(art,32f,100f,296f,200f,16f)
    if(art!=null && show.flag("talkShow")){
        val text = context.getString(S.schedule_talk_show)
        val style = ShowPillStyle
        val pill = nunitoPaint(context, style.size.toFloat(), style.weight, Color.WHITE, Paint.Align.CENTER)
        val padding = 2f * style.horizontal
        val radius = style.lineHeight / 2f + style.vertical
        val width = minOf(pill.measureText(text) + padding, 276f)
        paint.color = style.talkColor.toArgb()
        canvas.drawRoundRect(318f - width, 110f, 318f, 110f + radius * 2, radius, radius, paint)
        pill.textScaleX = minOf(1f, (width - padding) / pill.measureText(text).coerceAtLeast(1f))
        canvas.drawText(text, 318f - width / 2, 110f + radius - (pill.ascent() + pill.descent()) / 2, pill)
    }
    if(art==null) canvas.translate(0f,-212f)
    paint.letterSpacing=1.5f/11f
    label(context.getString(S.schedule_story_badge).uppercase(),32f,324f,11f)
    paint.letterSpacing=0f
    val bottom=lines(show.text("title"),34f,22.1f,338f,900)
    val locale=context.resources.configuration.locales[0]
    val skeleton = if (android.text.format.DateFormat.is24HourFormat(context)) "EEEMMMdHmmz" else "EEEMMMdhmmz"
    val date=android.icu.text.DateFormat.getInstanceForSkeleton(skeleton,locale).format(java.util.Date(show.number("startsAt")))
    val y=lines(date,18f,15.3f,bottom+6,800)+12
    val people=(listOfNotNull(show["host"].liveFields())+show.rows("djs")).take(4)
    people.forEachIndexed {i,person->
        val x=32f+(i%2)*151
        val top=y+(i/2)*39
        val avatar=portraits.getOrNull(i)
        if(avatar!=null)crop(avatar,x,top,30f,30f,15f)
        else {paint.color=0x44ffffff;canvas.drawCircle(x+15,top+15,15f,paint)
            paint.color=Color.WHITE
            canvas.drawCircle(x+15,top+12,3.5f,paint)
            canvas.drawRoundRect(x+8,top+17,x+22,top+23,4f,4f,paint)
        }
        if(i==0)label(context.getString(S.schedule_story_hosted_by),x+37,top+9,10f,104f,700)
        val name=person.text("profileName").ifBlank { "@"+LivePerson.parse(person).username.removePrefix("@") }
        label(name,x+38,top+if(i==0)26 else 20,14f,if(people.size==1)258f else 106f)
    }
    return packLiveStory(backdrop,bitmap).also {bitmap.recycle()}
}

@Composable
internal fun ShowPoster(show: LiveFields, instagram: Boolean, log: (String,String,String,String)->Unit,
                        viewPublished: (() -> Unit)? = null, close: () -> Unit) {
    androidx.compose.runtime.key(show["id"], show["revision"]) {
        PosterContent(show, instagram, log, viewPublished, close)
    }
}

@Composable
private fun PosterContent(show: LiveFields, instagram: Boolean, log: (String,String,String,String)->Unit,
                          viewPublished: (() -> Unit)?, close: () -> Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val link=show.text("shareURL").ifBlank { "https://corus.fm/shows/"+show.text("shareCode").ifBlank {show.text("id")} }
    var theme by remember {mutableStateOf<LiveStoryTheme?>(null)}
    var rendered by remember {mutableStateOf<Pair<LiveStoryTheme,LiveStoryLayers>?>(null)}
    // Keep the last frame visible during rendering, but never export a stale selection.
    val layers=rendered?.takeIf {it.first==theme}?.second
    var art by remember {mutableStateOf<Bitmap?>(null)}
    var portraits by remember {mutableStateOf<List<Bitmap?>>(emptyList())}
    var failed by remember {mutableStateOf(false)}
    var instagramHint by remember { mutableStateOf(false) }
    var copied by remember {mutableStateOf(false)}
    var saved by remember(theme) {mutableStateOf(false)}
    var busy by remember {mutableStateOf(false)}
    fun event(source:String,result:String)=log(show.text("id"),source,result,theme?.key.orEmpty())
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) {uri->
        if(uri!=null)scope.launch {
            failed=!withContext(Dispatchers.IO) {runCatching {
                context.contentResolver.openOutputStream(uri)?.use {layers?.preview?.compress(Bitmap.CompressFormat.PNG,100,it)}==true
            }.getOrDefault(false)}
            saved=!failed
            event("photos",if(failed)"error" else "saved")
        }
    }
    fun saveImage() {
        val image=layers?.preview ?: return
        if(busy)return
        if(Build.VERSION.SDK_INT<29) {save.launch("corus-show.png");return}
        busy=true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val resolver=context.contentResolver
                    val values=ContentValues().apply {
                        put(Media.DISPLAY_NAME,"Corus-${System.currentTimeMillis()}.png")
                        put(Media.MIME_TYPE,"image/png")
                        put(Media.RELATIVE_PATH,"Pictures/Corus")
                        put(Media.IS_PENDING,1)
                    }
                    val uri=checkNotNull(resolver.insert(Media.EXTERNAL_CONTENT_URI,values))
                    try {
                        check(resolver.openOutputStream(uri)?.use {image.compress(Bitmap.CompressFormat.PNG,100,it)}==true)
                        check(resolver.update(uri,ContentValues().apply{put(Media.IS_PENDING,0)},null,null)==1)
                    } catch(e:Exception){resolver.delete(uri,null,null);throw e}
                }
                saved=true;failed=false;event("photos","saved")
            } catch(e:Exception){ensureActive();failed=true;event("photos","error")}
            finally {busy=false}
        }
    }
    LaunchedEffect(show["id"],show["revision"]) {
        suspend fun load(url:String?,size:Int):Bitmap? {
            if(url.isNullOrBlank())return null
            val request=ImageRequest.Builder(context).data(url).size(size).allowHardware(false).build()
            return (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
        }
        val cover=async { load(show["imageURL"] as? String ?: (show["queueArtworkURLs"] as? List<*>)?.firstOrNull() as? String,1080) }
        portraits=(listOfNotNull(show["host"].liveFields())+show.rows("djs")).take(4).map {async{load(LivePerson.parse(it).avatar,180)}}.awaitAll()
        art=cover.await()
        rendered=null
        theme=if(art!=null)LiveStoryTheme.Frosted else LiveStoryTheme.Blue
    }
    LaunchedEffect(theme,art,portraits) {
        val choice=theme ?: return@LaunchedEffect
        failed=false
        val sticker=rendered?.second?.sticker
        try {
            val next=withContext(Dispatchers.Default) {
                if(sticker==null) renderShowPoster(context,show,choice,art,portraits)
                else compositeLiveStory(renderLiveStoryBackground(choice,art,true),sticker)
            }
            if(theme==choice)rendered=choice to next
        } catch(e:Exception){
            ensureActive()
            failed=true
        }
    }
    fun copyLink() {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Corus",link))
        copied=true
    }
    fun png(bitmap:Bitmap):Uri {
        val file=File.createTempFile("show_",".png",context.cacheDir)
        file.outputStream().use {check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))}
        return FileProvider.getUriForFile(context,context.packageName+".provider",file)
    }
    fun send(source:String, task:suspend ()->Unit) {
        if(busy)return
        busy=true
        scope.launch {
            try { failed=false; task(); event(source,if(source=="copy_link")"copied" else "handoff") }
            catch(e:Exception){ensureActive(); failed=true; event(source,"error")}
            finally {busy=false}
        }
    }
    LiveSheet(stringResource(S.schedule_share), close, large=true, sheetToolbar=true, horizontalContentPadding=0.dp, headerActions={
        IconButton(onClick=close) { Icon(Icons.Default.Close,stringResource(S.corus_live_close),tint=CorusColors.Text) }
    }) {
        Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(top=10.dp), horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.spacedBy(10.dp)) {
            if(viewPublished!=null) {
                LiveText("✓ " + stringResource(S.schedule_published), CorusFont.custom(800,15))
                TextButton(viewPublished){LiveText(stringResource(S.schedule_view_show), CorusFont.captionMedium, CorusColors.Accent)}
            }
            Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
                rendered?.let { (style, story) ->
                    val styleName = stringResource(style.label)
                    Image(story.preview.asImageBitmap(), show.text("title"), Modifier.semantics { stateDescription = styleName }.widthIn(max=280.dp).fillMaxHeight().aspectRatio(9f/16f).clip(RoundedCornerShape(12.dp))) }
                    ?: if(!failed) CircularProgressIndicator(color=CorusColors.Accent) else Unit
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal=12.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                LiveStoryTheme.available(art).forEach { choice->
                    val title=stringResource(choice.label)
                    Column(Modifier.widthIn(min=52.dp).heightIn(min=56.dp)
                        .clickable(enabled=!busy && (rendered!=null || failed)) {theme=choice}
                        .semantics {contentDescription=title;selected=theme==choice},
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        val swatch=Modifier.size(36.dp).border(2.dp,if(theme==choice)CorusColors.Accent else Ink.Transparent,CircleShape).padding(4.dp).clip(CircleShape)
                        if(choice==LiveStoryTheme.Frosted && art!=null) Image(remember(art){Bitmap.createScaledBitmap(art!!,6,6,true).asImageBitmap()},null,swatch.background(Ink.Black),alpha=.58f,contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                        else Box(swatch.background(when(choice){
                            LiveStoryTheme.AfterHours->androidx.compose.ui.graphics.Brush.linearGradient(listOf(Ink(0xff5750f2),Ink(0xff32102e),Ink(0xfff02f98)))
                            else->androidx.compose.ui.graphics.SolidColor(if(choice==LiveStoryTheme.Blue)Ink(0xff6495ed) else Ink(0xff172d58))
                        }))
                        LiveText(title,CorusFont.captionMedium,CorusColors.Text,lines=1)
                    }
                }
            }
            if(failed)LiveText(stringResource(S.schedule_error))
            HorizontalDivider(color=CorusColors.CardBackground)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                if(instagram && isInstagramAvailable(context)) InstagramShareButton(busy || layers==null) {
                    val story=layers ?: return@InstagramShareButton
                    send("instagram") {
                        val (bg,sticker)=withContext(Dispatchers.IO){png(story.backdrop) to png(story.sticker)}
                        for(uri in listOf(bg,sticker))context.grantUriPermission("com.instagram.android",uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        copyLink()
                        val accessibility=context.getSystemService(android.view.accessibility.AccessibilityManager::class.java)
                        instagramHint=true
                        try {
                            withFrameNanos { }
                            delay(if(accessibility.isTouchExplorationEnabled) 3500L else 1870L)
                            context.startActivity(buildAddToStoryIntent(bg,link,context.packageName,sticker).setPackage("com.instagram.android"))
                        } finally { instagramHint=false }
                    }
                }
                if(isWhatsAppAvailable(context)) ShareActionButton(stringResource(S.share_post_whatsapp),painter=painterResource(R.drawable.whatsapp_logo),backgroundColor=Ink(0xff25d366),iconTint=Ink.White) {
                    send("whatsapp"){context.startActivity(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,link).setPackage("com.whatsapp"))}
                }
                XShareButton { send("x") {
                    val url=Uri.parse("https://twitter.com/intent/tweet").buildUpon().appendQueryParameter("text",context.getString(S.schedule_social_title,show.text("title"))).appendQueryParameter("url",link).build()
                    context.startActivity(Intent(Intent.ACTION_VIEW,url))
                } }
                ShareActionButton(stringResource(S.share_post_share_link),Icons.Default.Share){send("system_link"){shareLiveLink(context,link)}}
                ShareActionButton(stringResource(if(copied)S.thread_copied else S.schedule_copy_link),if(copied)Icons.Default.Check else Icons.Default.ContentCopy){send("copy_link"){copyLink()}}
                ShareActionButton(stringResource(S.instagram_v2_share_image),Icons.Default.Image){
                    val image=layers?.preview ?: return@ShareActionButton
                    send("system_image"){
                        val uri=withContext(Dispatchers.IO){png(image)}
                        val intent=Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM,uri).putExtra(Intent.EXTRA_TEXT,link).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        context.startActivity(Intent.createChooser(intent,context.getString(S.instagram_v2_share_image)))
                    }
                }
                ShareActionButton(stringResource(S.schedule_save_image),if(saved)Icons.Default.Check else Icons.Default.Download){saveImage()}
            }
        }
        InstagramCopiedBanner(instagramHint,true)
        }
    }
}
