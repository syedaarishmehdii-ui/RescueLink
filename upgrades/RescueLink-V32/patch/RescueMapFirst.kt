package com.rescuelink.app

import android.graphics.Paint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.util.Locale
import kotlin.math.*

private data class MapCamera(val x:Double=.5,val y:Double=.5,val zoom:Double=0.0)
private data class SearchSpot(val name:String,val subtitle:String,val point:Point,val local:Boolean)
private data class CitySpot(val name:String,val ascii:String,val country:String,val region:String,val p:Point)
private fun worldX(lon:Double)=(lon+180.0)/360.0
private fun worldY(lat:Double):Double{val r=Math.toRadians(lat.coerceIn(-85.0511,85.0511));return (.5-ln(tan(PI/4+r/2))/(2*PI)).coerceIn(0.0,1.0)}
private fun pointAt(x:Double,y:Double):Point=Point(Math.toDegrees(atan(sinh(PI*(1-2*y.coerceIn(0.0,1.0))))),((x%1+1)%1)*360-180)
private fun focus(p:Point,z:Double)=MapCamera(worldX(p.lon),worldY(p.lat),z)
private fun worldSize(width:Int,z:Double)=width.coerceAtLeast(1)*2.0.pow(z)
private fun nearDelta(x:Double)=((x+.5)%1+1)%1-.5
private fun visibleTiles(camera:MapCamera,screen:IntSize,pack:TilePackInfo):List<TileKey>{
    if(screen.width==0||screen.height==0)return emptyList()
    val scale=worldSize(screen.width,camera.zoom)
    val z=floor(log2(scale/256.0)).toInt().coerceIn(pack.min,pack.max)
    val n=1 shl z
    val x0=floor((camera.x-screen.width/2.0/scale)*n).toInt()
    val x1=floor((camera.x+screen.width/2.0/scale)*n).toInt()
    val y0=floor((camera.y-screen.height/2.0/scale)*n).toInt().coerceIn(0,n-1)
    val y1=floor((camera.y+screen.height/2.0/scale)*n).toInt().coerceIn(0,n-1)
    if((x1-x0+1L)*(y1-y0+1L)>48L)return emptyList()
    return (x0..x1).flatMap{x->(y0..y1).map{y->TileKey(z,((x%n)+n)%n,y)}}.distinct()
}
@Composable fun MapFirstExplore(c:RescueController,initialFilter:String,requestLocation:()->Unit) {
    var polygons by remember{mutableStateOf<List<List<Point>>>(emptyList())}
    var cities by remember{mutableStateOf<List<CitySpot>>(emptyList())}
    var camera by remember{mutableStateOf(c.fix?.let{focus(Point(it.lat,it.lon),13.0)}?:c.maps.regions.firstOrNull()?.let{focus(it.center,13.0)}?:MapCamera())}
    var measured by remember{mutableStateOf(IntSize.Zero)}
    var selected by remember{mutableStateOf<SearchSpot?>(null)}
    var query by remember{mutableStateOf("")}
    var filter by remember(initialFilter){mutableStateOf(initialFilter)}
    var searching by remember{mutableStateOf(false)}
    var showDownloads by remember{mutableStateOf(false)}
    var radius by remember{mutableStateOf("1500")}
    var downloadName by remember{mutableStateOf("Selected area")}
    var mapStatus by remember{mutableStateOf("")}
    var start by remember{mutableStateOf<Point?>(null)}
    var pickStart by remember{mutableStateOf(false)}
    var route by remember{mutableStateOf<LocalRoute?>(null)}
    var routeStatus by remember{mutableStateOf("")}
    var routeBusy by remember{mutableStateOf(false)}
    val mapPrefs=remember{c.activity.getSharedPreferences("rescuelink_map_v32",android.content.Context.MODE_PRIVATE)}
    var onlineMode by remember{mutableStateOf(mapPrefs.getBoolean("online",true))}
    LaunchedEffect(onlineMode){mapPrefs.edit().putBoolean("online",onlineMode).apply()}
    var confirmOnline by remember{mutableStateOf(false)}
    var onlineStatus by remember{mutableStateOf("")}
    var onlineResults by remember{mutableStateOf<List<SearchSpot>>(emptyList())}
    var onlineSearchStatus by remember{mutableStateOf("")}
    var searchingOnline by remember{mutableStateOf(false)}
    var searchConsent by remember{mutableStateOf(false)}
    var routeConsent by remember{mutableStateOf<Pair<Point,Point>?>(null)}
    var routeVersion by remember{mutableIntStateOf(0)}
    var pack by remember{mutableStateOf<TilePackInfo?>(null)}
    var tiles by remember{mutableStateOf<List<MapRasterTile>>(emptyList())}
    var importing by remember{mutableStateOf(false)}
    var deletePack by remember{mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    LaunchedEffect(Unit){
        val data=withContext(Dispatchers.IO){runCatching{
            val a=JSONArray(c.activity.assets.open("world_land.json").bufferedReader().use{it.readText()})
            val rings=List(a.length()){i->val r=a.getJSONArray(i);List(r.length()){j->r.getJSONArray(j).let{Point(it.getDouble(1),it.getDouble(0))}}}
            val b=JSONArray(c.activity.assets.open("world_cities.json").bufferedReader().use{it.readText()})
            val list=List(b.length()){i->b.getJSONArray(i).let{CitySpot(it.getString(0),it.getString(5),it.getString(1),it.getString(2),Point(it.getDouble(3),it.getDouble(4)))}}
            rings to list
        }.getOrNull()}
        if(data!=null){polygons=data.first;cities=data.second}else mapStatus="World overview unavailable."
        pack=readPackInfo(c.activity)
    }
    LaunchedEffect(camera,measured,pack,onlineMode,c.online){
        if(measured.width==0)return@LaunchedEffect
        delay(220)
        if(onlineMode&&c.online){
            onlineStatus="Loading online streets…"
            val loaded=loadOnlineTiles(c.activity,visibleTiles(camera,measured,TilePackInfo(0,0,19)))
            tiles=loaded;onlineStatus=if(loaded.isNotEmpty())"Online street map"else"Online tiles unavailable · showing offline overview"
        }else{
            val p=pack
            tiles=if(p!=null)readTiles(c.activity,visibleTiles(camera,measured,p))else emptyList()
            onlineStatus=if(onlineMode)"No internet · offline mode"else""
        }
    }
    val tilePicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)scope.launch{
            importing=true;mapStatus="Copying map to private storage…"
            try{pack=importTilePack(c.activity,uri);tiles=emptyList();mapStatus="Offline raster pack imported."}
            catch(e:Exception){mapStatus=e.message?.take(130)?:"Map import failed"}
            finally{importing=false}
        }
    }
    val results=remember(query,filter,c.maps.regions,cities,camera,searching,onlineResults){
        if(!searching)emptyList()
        else {
            val q=query.trim();val center=pointAt(camera.x,camera.y)
            val local=c.maps.regions.flatMap{r->r.places.map{p->SearchSpot(p.name,r.name+" · "+(categories[p.category]?:p.category),p.point,true) to p.category}}
                .filter{(filter=="all"||it.second==filter)&&(q.isBlank()||it.first.name.contains(q,true)||it.first.subtitle.contains(q,true))}
                .map{it.first}.distinctBy{Triple(it.name,it.point.lat,it.point.lon)}.sortedBy{meters(center,it.point)}.take(22)
            val world=if(q.length>=2&&filter=="all")cities.asSequence().filter{it.name.contains(q,true)||it.ascii.contains(q,true)||it.country.contains(q,true)||it.region.contains(q,true)}.sortedBy{if(it.name.equals(q,true))0 else 1}.take(12).map{SearchSpot(it.name,it.region+", "+it.country,it.p,false)}.toList()else emptyList()
            (onlineResults+local+world).distinctBy{Triple(it.name,it.point.lat,it.point.lon)}.take(28)
        }
    }
    fun select(s:SearchSpot){routeVersion++;routeBusy=false;selected=s;camera=focus(s.point,if(s.local||s.subtitle.startsWith("Online"))14.0 else 7.0);query=s.name;searching=false;route=null;routeStatus="";pickStart=false}
    fun gpsStart():Point?=c.fix?.takeIf{c.now-it.time in 0..120000&&it.accuracy<=100f}?.let{Point(it.lat,it.lon)}
    fun directions(){
        val dest=selected?.point?:return
        val origin=start?:gpsStart()
        if(origin==null){routeStatus="Choose a start point on the map, or enable a fresh GPS location.";return}
        val regions=c.maps.regions
        val version=++routeVersion;routeBusy=true;routeStatus="Finding a path in downloaded roads…";route=null
        scope.launch{
            val result=withContext(Dispatchers.Default){walkingRoute(regions,origin,dest)}
            if(version!=routeVersion)return@launch
            route=result;routeBusy=false
            routeStatus=if(result!=null)"Approximate walking route · ${distanceLabel(result.distance)}. Check access and safety on the ground."else"No connected walking path in saved road data."
            if(result==null&&onlineMode&&c.online)routeConsent=origin to dest
            if(result!=null){val midpoint=Point((origin.lat+dest.lat)/2,(origin.lon+dest.lon)/2);camera=focus(midpoint,13.0)}
        }
    }
    val mapBg=if(c.dark)Color(0xFF0C151C)else Color(0xFFDFEAF0)
    val land=if(c.dark)Color(0xFF2C3435)else Color(0xFFE1E5DA)
    val localBg=if(c.dark)Color(0xFF17191A)else Color(0xFFF2F0E8)
    val labelColor=if(c.dark)Color(0xFFE5E8E9)else Color(0xFF35434B)
    val road=if(c.dark)Color(0xFF85888D)else Color(0xFFB4B6B9)
    val main=if(c.dark)Color(0xFFBCC1C5)else Color(0xFFFFFFFF)
    val red=Color(0xFFEF253D)
    val blue=Color(0xFF487FE7)
    Box(Modifier.fillMaxSize().background(mapBg)){
        Canvas(Modifier.fillMaxSize().onSizeChanged{measured=it}.pointerInput(Unit){detectTransformGestures{centroid,pan,factor,_->
            val old=worldSize(size.width,camera.zoom);val z=(camera.zoom+log2(factor.toDouble().coerceAtLeast(.001))).coerceIn(0.0,20.0);val scale=worldSize(size.width,z)
            val anchorX=camera.x+(centroid.x-size.width/2.0)/old
            val anchorY=camera.y+(centroid.y-size.height/2.0)/old
            camera=MapCamera(((anchorX-(centroid.x+pan.x-size.width/2.0)/scale)%1+1)%1,(anchorY-(centroid.y+pan.y-size.height/2.0)/scale).coerceIn(0.0,1.0),z)
            searching=false
        }}.pointerInput(Unit){detectTapGestures{tap->
            val scale=worldSize(size.width,camera.zoom)
            val p=pointAt(camera.x+(tap.x-size.width/2.0)/scale,camera.y+(tap.y-size.height/2.0)/scale)
            if(pickStart){routeVersion++;routeBusy=false;start=p;pickStart=false;route=null;routeStatus="Start selected. Tap Directions."}
            else {routeVersion++;routeBusy=false;searching=false;selected=SearchSpot("Dropped pin","Map coordinates",p,c.maps.regions.any{meters(it.center,p)<it.radius});route=null;routeStatus=""}
        }}){
            val scale=worldSize(size.width.toInt(),camera.zoom)
            fun project(p:Point)=Offset((center.x+nearDelta(worldX(p.lon)-camera.x)*scale).toFloat(),(center.y+(worldY(p.lat)-camera.y)*scale).toFloat())
            fun onScreen(p:Offset,margin:Float=80f)=p.x in -margin..size.width+margin&&p.y in -margin..size.height+margin
            drawRect(mapBg)
            if(camera.zoom<=10){
                polygons.forEach{ring->if(ring.size>=3){
                    var prev=worldX(ring[0].lon);val xs=ArrayList<Double>();xs.add(prev)
                    for(i in 1 until ring.size){val raw=worldX(ring[i].lon);val x=prev+nearDelta(raw-prev);xs.add(x);prev=x}
                    for(shift in -1..1){
                        val minX=xs.minOrNull()!!+shift;val maxX=xs.maxOrNull()!!+shift
                        if(maxX<camera.x-size.width/scale/2||minX>camera.x+size.width/scale/2)continue
                        val path=Path()
                        ring.forEachIndexed{i,p->val x=(center.x+(xs[i]+shift-camera.x)*scale).toFloat();val y=(center.y+(worldY(p.lat)-camera.y)*scale).toFloat();if(i==0)path.moveTo(x,y)else path.lineTo(x,y)}
                        path.close();drawPath(path,land)
                    }
                }}
            }else drawRect(localBg)
            tiles.forEach{tile->
                val n=1 shl tile.key.z;val extent=scale/n
                val x=center.x+nearDelta((tile.key.x+.5)/n-camera.x)*scale-extent/2
                val y=center.y+(tile.key.y.toDouble()/n-camera.y)*scale
                if(extent in 1.0..10000.0)drawImage(tile.bitmap.asImageBitmap(),dstOffset=IntOffset(x.roundToInt(),y.roundToInt()),dstSize=IntSize(extent.roundToInt().coerceAtLeast(1),extent.roundToInt().coerceAtLeast(1)))
            }
            if(camera.zoom>=8){
                c.maps.regions.forEach{region->
                    val p=project(region.center)
                    val radiusPx=(region.radius/40075000.0/cos(Math.toRadians(region.center.lat))*scale).toFloat()
                    if(onScreen(p,radiusPx+300)){
                        if(tiles.isEmpty())drawCircle(if(c.dark)Color(0xFF2C3534)else Color(0xFFE1E9D9),radiusPx,p)
                        region.roads.forEach{r->if(r.points.size>1){
                            val major=r.type in setOf("motorway","trunk","primary","secondary","tertiary")
                            val path=Path();val first=project(r.points[0]);path.moveTo(first.x,first.y);r.points.drop(1).forEach{pt->val q=project(pt);path.lineTo(q.x,q.y)}
                            drawPath(path,road,style=Stroke(if(major)4.dp.toPx()else 1.8.dp.toPx(),cap=StrokeCap.Round))
                            if(major)drawPath(path,main,style=Stroke(2.3.dp.toPx(),cap=StrokeCap.Round))
                        }}
                        if(camera.zoom>=12)region.places.filter{it.category!="street"&&(filter=="all"||it.category==filter)}.forEach{p->val o=project(p.point);if(onScreen(o,0f))drawCircle(if(p.category=="hospital"||p.category=="clinic")red else labelColor,3.5.dp.toPx(),o)}
                    }
                }
            }
            if(camera.zoom in 2.0..11.0){
                val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=labelColor.toArgb();textSize=10.sp.toPx()}
                val occupied=HashSet<Pair<Int,Int>>()
                cities.asSequence().map{it to project(it.p)}.filter{onScreen(it.second,0f)}.take(300).forEach{(city,p)->
                    val key=(p.x/(85.dp.toPx())).toInt() to (p.y/(24.dp.toPx())).toInt()
                    if(occupied.add(key)){drawCircle(labelColor,2.dp.toPx(),p);drawContext.canvas.nativeCanvas.drawText(city.name,p.x+5.dp.toPx(),p.y-4.dp.toPx(),paint)}
                }
            }
            route?.let{r->if(r.points.size>=2){val path=Path();val a=project(r.points.first());path.moveTo(a.x,a.y);r.points.drop(1).forEach{p->val x=project(p);path.lineTo(x.x,x.y)};drawPath(path,Color.White,style=Stroke(7.dp.toPx(),cap=StrokeCap.Round));drawPath(path,blue,style=Stroke(4.5.dp.toPx(),cap=StrokeCap.Round))}}
            start?.let{drawCircle(blue,7.dp.toPx(),project(it))}
            c.fix?.let{val o=project(Point(it.lat,it.lon));if(onScreen(o,0f)){drawCircle(blue.copy(alpha=.24f),12.dp.toPx(),o);drawCircle(Color.White,7.dp.toPx(),o);drawCircle(blue,5.dp.toPx(),o)}}
            selected?.let{val o=project(it.point);drawCircle(Color.White,9.dp.toPx(),o);drawCircle(red,6.dp.toPx(),o)}
        }
        Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Surface(shape=RoundedCornerShape(22.dp),shadowElevation=8.dp,color=MaterialTheme.colorScheme.surface){
                OutlinedTextField(query,{query=it.take(120);searching=true;onlineResults=emptyList();onlineSearchStatus=""},Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("Search city, street or place")},leadingIcon={Text("⌕",fontSize=26.sp)},trailingIcon={TextButton(onClick={query="";onlineResults=emptyList();searching=!searching;routeVersion++;routeBusy=false;selected=null;route=null;routeStatus=""}){Text(if(query.isNotEmpty())"Clear"else"Find")}},shape=RoundedCornerShape(22.dp))
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                listOf("all" to "All","hospital" to "Hospitals","police" to "Police","fuel" to "Fuel","cafe" to "Cafés","pharmacy" to "Pharmacy").forEach{(id,name)->FilterChip(selected=filter==id,onClick={filter=id;query="";onlineResults=emptyList();searching=true},label={Text(name)},colors=FilterChipDefaults.filterChipColors(containerColor=MaterialTheme.colorScheme.surface))}
            }
            if(searching)Surface(shape=RoundedCornerShape(16.dp),shadowElevation=7.dp,color=MaterialTheme.colorScheme.surface){
                Column(Modifier.fillMaxWidth().padding(9.dp)){
                    if(onlineMode&&c.online&&query.trim().length>=2)OutlinedButton(onClick={searchConsent=true},enabled=!searchingOnline,modifier=Modifier.fillMaxWidth()){Text(if(searchingOnline)"Searching…"else"Search worldwide online")}
                    if(onlineSearchStatus.isNotBlank())Text(onlineSearchStatus,fontSize=12.sp)
                    if(results.isEmpty())Text(if(query.length<2&&filter=="all")"Search a city, or download an area for nearby places."else"No matching saved place. Try another search or download the area.",fontSize=12.sp)
                    LazyColumn(Modifier.heightIn(max=220.dp)){items(results){s->TextButton(onClick={select(s)},modifier=Modifier.fillMaxWidth()){Column(Modifier.weight(1f)){Text(s.name,maxLines=1,fontWeight=FontWeight.Bold);Text(s.subtitle,fontSize=11.sp,maxLines=1)}}}}
                    TextButton(onClick={searching=false}){Text("Close results")}
                }
            }
        }
        Column(Modifier.align(Alignment.CenterEnd).padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            listOf("+" to {camera=camera.copy(zoom=(camera.zoom+1).coerceAtMost(20.0));Unit},"−" to {camera=camera.copy(zoom=(camera.zoom-1).coerceAtLeast(0.0));Unit},"◎" to {val f=c.fix;if(f!=null)camera=focus(Point(f.lat,f.lon),14.0)else requestLocation();Unit},"⊕" to {camera=MapCamera();Unit}).forEach{(label,action)->Surface(onClick=action,shape=RoundedCornerShape(14.dp),shadowElevation=6.dp,color=MaterialTheme.colorScheme.surface){Box(Modifier.size(45.dp),contentAlignment=Alignment.Center){Text(label,fontSize=24.sp)}}}
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
            if(selected!=null||pickStart||routeStatus.isNotBlank())Surface(shape=RoundedCornerShape(20.dp),shadowElevation=6.dp,color=MaterialTheme.colorScheme.surface){
                Column(Modifier.fillMaxWidth().padding(13.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    if(pickStart)Text("Tap the map to choose your starting point.",fontWeight=FontWeight.Bold)
                    selected?.let{s->
                        Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(s.name,fontSize=18.sp,fontWeight=FontWeight.Bold,maxLines=1);Text(s.subtitle,fontSize=12.sp,maxLines=1)};TextButton(onClick={routeVersion++;routeBusy=false;selected=null;route=null;routeStatus="";pickStart=false}){Text("Close")}}
                        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){Button(onClick={directions()},enabled=!routeBusy&&!pickStart,modifier=Modifier.weight(1f)){Text("Directions")};OutlinedButton(onClick={routeVersion++;routeBusy=false;pickStart=!pickStart;route=null;routeStatus=""},modifier=Modifier.weight(1f)){Text("Set start")}}
                        if(start!=null)TextButton(onClick={routeVersion++;routeBusy=false;start=null;route=null;routeStatus=""}){Text("Use current GPS instead")}
                    }
                    if(routeBusy)LinearProgressIndicator(Modifier.fillMaxWidth())
                    if(routeStatus.isNotBlank())Text(routeStatus,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Surface(shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.surface,shadowElevation=4.dp){
                Row(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){Text(if(onlineMode)onlineStatus.ifBlank{"Online street map"}else if(pack!=null)"Offline map pack"else"Offline world overview",fontWeight=FontWeight.Bold,fontSize=12.sp);Text("${c.maps.regions.size} saved road areas · ${cities.size} cities",fontSize=10.sp)}
                    TextButton(onClick={if(onlineMode){onlineMode=false;tiles=emptyList()}else confirmOnline=true}){Text(if(onlineMode)"Offline"else"Online")}
                    TextButton(onClick={downloadName=selected?.name?:"Map area";showDownloads=true}){Text("Downloads")}
                }
            }
            TextButton(onClick={c.open(android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://www.openstreetmap.org/copyright")))},contentPadding=PaddingValues(2.dp)){Text("Natural Earth · © OpenStreetMap contributors · FOSSGIS routing",fontSize=9.sp,color=labelColor)}
        }
    }
    if(confirmOnline)AlertDialog(onDismissRequest={confirmOnline=false},title={Text("Full online street map")},text={Text("View streets worldwide inside RescueLink using OpenStreetMap's interactive map service. Your viewed area and internet address will be sent to the map provider. No bulk downloads; switch Offline anytime to use the built-in map and your saved regions.")},confirmButton={Button(onClick={confirmOnline=false;onlineMode=true;tiles=emptyList()}){Text("Open online map")}},dismissButton={TextButton(onClick={confirmOnline=false}){Text("Cancel")}})
    if(searchConsent)AlertDialog(onDismissRequest={searchConsent=false},title={Text("Search online?")},text={Text("This sends your typed place name to the public OpenStreetMap search service. Do not enter confidential addresses. Offline city and saved-place search remain available." )},confirmButton={Button(onClick={
        searchConsent=false;val requested=query.trim();searchingOnline=true;onlineSearchStatus="Searching…"
        scope.launch{
            val result=runCatching{onlinePlaceSearch(requested)}
            searchingOnline=false
            if(query.trim()==requested){
                onlineResults=result.getOrDefault(emptyList()).map{SearchSpot(it.name,"Online · "+it.details,it.point,false)}
                onlineSearchStatus=if(result.isSuccess){if(onlineResults.isEmpty())"No online results."else"Worldwide results"}else"Online search unavailable. Try the offline index."
            }
        }
    }){Text("Search")}},dismissButton={TextButton(onClick={searchConsent=false}){Text("Cancel")}})
    routeConsent?.let{(origin,dest)->AlertDialog(onDismissRequest={routeConsent=null},title={Text("Find a route online?")},text={Text("A route was not found offline. This will send the chosen start and destination coordinates to the FOSSGIS walking-route service. It may retain request logs; do not share private locations." )},confirmButton={Button(onClick={
        routeConsent=null;val version=++routeVersion;routeBusy=true;routeStatus="Finding online walking route…"
        scope.launch{
            val r=runCatching{onlineWalkingRoute(origin,dest)}.getOrNull()
            if(version==routeVersion){routeBusy=false;route=r;routeStatus=if(r==null)"Online route unavailable. Try another start or destination."else"Online walking route · ${distanceLabel(r.distance)}. Check route accessibility and safety." 
                if(r!=null){val midpoint=Point((origin.lat+dest.lat)/2,(origin.lon+dest.lon)/2);val span=max(abs(worldX(origin.lon)-worldX(dest.lon)),abs(worldY(origin.lat)-worldY(dest.lat)));camera=focus(midpoint,if(span>0)log2(.6/span).coerceIn(0.0,14.0)else 14.0)}
            }
        }
    }){Text("Find route")}},dismissButton={TextButton(onClick={routeConsent=null}){Text("Cancel")}})}
    if(showDownloads)AlertDialog(onDismissRequest={if(!importing)showDownloads=false},title={Text("Offline downloads")},text={
        Column(Modifier.heightIn(max=460.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp)){
            Text("World outlines and city search are already installed. Download road data for one local area, or import a raster MBTiles map file you are authorized to use.")
            OutlinedTextField(downloadName,{downloadName=it.take(80)},label={Text("Area name")},singleLine=true)
            OutlinedTextField(radius,{radius=it},label={Text("Radius (500–1500 metres)")},singleLine=true)
            val point=selected?.point?:pointAt(camera.x,camera.y)
            Text(String.format(Locale.US,"Centre: %.5f, %.5f",point.lat,point.lon),fontSize=12.sp)
            Button(onClick={val r=radius.toIntOrNull();if(r==null)c.toast("Enter radius 500–1500")else scope.launch{val result=c.maps.download(downloadName,point,r);if(result!=null)camera=focus(result.center,13.0)}},enabled=!c.maps.busy&&!importing,modifier=Modifier.fillMaxWidth()){Text(if(c.maps.busy)"Downloading…"else"Download streets and places")}
            if(c.maps.busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(c.maps.status.isNotBlank())Text(c.maps.status,fontSize=12.sp)
            c.maps.regions.forEach{r->Row(verticalAlignment=Alignment.CenterVertically){Text(r.name,modifier=Modifier.weight(1f),fontSize=13.sp);TextButton(onClick={camera=focus(r.center,13.0);showDownloads=false;selected=null;route=null;routeStatus=""}){Text("Open")};TextButton(onClick={c.maps.delete(r);route=null;routeStatus=""},enabled=!routeBusy){Text("Delete")}}}
            HorizontalDivider()
            Text("Raster MBTiles pack",fontWeight=FontWeight.Bold)
            Text(pack?.let{"Saved: %.1f MB · tile zoom %d–%d".format(it.bytes/1048576.0,it.min,it.max)}?:"No large raster map imported. This is optional; the built-in map is available offline.",fontSize=12.sp)
            OutlinedButton(onClick={tilePicker.launch(arrayOf("*/*"))},enabled=!importing&&!c.maps.busy,modifier=Modifier.fillMaxWidth()){Text(if(importing)"Importing…"else"Import offline .mbtiles")}
            if(pack!=null)TextButton(onClick={deletePack=true},enabled=!importing){Text("Remove map pack")}
            if(importing)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(mapStatus.isNotBlank())Text(mapStatus,fontSize=12.sp)
            Text("Raster tiles are display-only: they do not add searchable addresses or offline routes. No bulk world road database is included.",fontSize=12.sp)
            TextButton(onClick={c.open(android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://www.openstreetmap.org/fixthemap")))}){Text("Report a map issue")}
        }
    },confirmButton={TextButton(onClick={showDownloads=false},enabled=!importing){Text("Done")}})
    if(deletePack)AlertDialog(onDismissRequest={deletePack=false},title={Text("Remove raster map?")},text={Text("Saved local road areas and the built-in world view will stay.")},confirmButton={Button(onClick={deletePack=false;scope.launch{if(deleteTilePack(c.activity)){pack=null;tiles=emptyList();mapStatus="Map pack removed"}}}){Text("Remove")}},dismissButton={TextButton(onClick={deletePack=false}){Text("Cancel")}})
}
