package dev.plume

/**
 * Hidden home items keep their insertion order beside the StringSet read by the provider (audit B4).
 * SharedPreferences returns a HashSet, so trimming its list used to drop arbitrary keys instead of the oldest.
 * Keys hidden before this order existed have no known age: they are treated as the oldest.
 */
internal const val HIDDEN_LIMIT=256
internal fun appendHidden(stored:Set<String>,order:List<String>,key:String,limit:Int=HIDDEN_LIMIT):Pair<Set<String>,List<String>> {
    val known=order.filter {it in stored}.distinct()
    val legacy=(stored-known.toSet()).sorted()
    val next=((legacy+known).filter {it!=key}+key).takeLast(limit)
    return next.toSet() to next
}
internal fun hiddenOrderKey(set:String)=set+"_order"
internal fun decodeHiddenOrder(json:String?):List<String> = runCatching {
    val array=org.json.JSONArray(json ?: "[]")
    (0 until array.length()).map {array.getString(it)}
}.getOrDefault(emptyList())
internal fun encodeHiddenOrder(order:List<String>)=org.json.JSONArray(order).toString()
