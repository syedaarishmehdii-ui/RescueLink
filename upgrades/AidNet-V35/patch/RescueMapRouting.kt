package com.rescuelink.app

import java.util.PriorityQueue

internal data class LocalRoute(val points:List<Point>,val distance:Double)
internal fun walkingRoute(regions:List<Region>,origin:Point,destination:Point):LocalRoute? {
    // Build from real OSM node IDs. Never connect roads merely because they cross visually.
    val points=HashMap<Long,Point>()
    val edges=HashMap<Long,MutableList<Pair<Long,Double>>>()
    var count=0
    for(region in regions)for(road in region.roads){
        if(!road.walkable||road.nodes.size!=road.points.size)continue
        for(i in 0 until road.nodes.lastIndex){
            val a=road.nodes[i];val b=road.nodes[i+1]
            if(a<=0||b<=0||a==b)continue
            val p=road.points[i];val q=road.points[i+1]
            val d=meters(p,q)
            if(!d.isFinite()||d<=0||d>2500)continue
            if(++count>260000)return null
            points[a]=p;points[b]=q
            if(road.footDirection>=0)edges.getOrPut(a){mutableListOf()}.add(b to d)
            if(road.footDirection<=0)edges.getOrPut(b){mutableListOf()}.add(a to d)
        }
    }
    if(points.isEmpty())return null
    val a=points.entries.minByOrNull{meters(origin,it.value)}?:return null
    val b=points.entries.minByOrNull{meters(destination,it.value)}?:return null
    if(a.key==b.key||meters(origin,a.value)>150||meters(destination,b.value)>150)return null
    val distances=HashMap<Long,Double>();val parent=HashMap<Long,Long>()
    val queue=PriorityQueue<Pair<Long,Double>>(compareBy{it.second})
    distances[a.key]=0.0;queue.add(a.key to 0.0)
    while(queue.isNotEmpty()){
        val (node,d)=queue.poll()
        if(d!=(distances[node]?:Double.POSITIVE_INFINITY))continue
        if(node==b.key)break
        edges[node].orEmpty().forEach{(next,w)->
            val candidate=d+w
            if(candidate<(distances[next]?:Double.POSITIVE_INFINITY)){
                distances[next]=candidate;parent[next]=node;queue.add(next to candidate)
            }
        }
    }
    val distance=distances[b.key]?:return null
    val route=ArrayList<Point>();var node=b.key
    while(true){
        route.add(points[node]?:return null)
        if(node==a.key)break
        node=parent[node]?:return null
        if(route.size>points.size)return null
    }
    return LocalRoute(route.asReversed(),distance)
}
