package dev.plume

import android.content.Intent
import android.net.Uri

/** Only accept public channel destinations, reconstructed with an explicit package. */
internal object StationLinks {
    private val historical=setOf("france2","france3","france4","france5","arte","bfmtv","cnews","cstar","lequipe","rmcstory","rmcdecouverte","franceinfo")
    private val play=Regex("""molotov://deeplink\?id=play&source=amazon-livetv&type=action&video_id=([1-9][0-9]{0,6})&video_type=channel""")
    fun historical(c:LiveChannel):String? {
        if(c.id !in historical) return null
        val id=stations.firstOrNull { it.id==c.id && it.route==TvOutlet.MOLOTOV }?.path?.substringBefore('/') ?: return null
        return "molotov://deeplink?id=play&source=amazon-livetv&type=action&video_id="+id+"&video_type=channel"
    }
    fun intent(raw:String?,out:TvOutlet):Intent? {
        if(raw==null || raw.length>320 || out.pkg==null) return null
        val safe=when {
            out==TvOutlet.MOLOTOV && play.matches(raw)->true
            !safeChannelUrl(raw,out)->false
            out==TvOutlet.MOLOTOV->raw.matches(Regex("""https://www\.molotov\.tv/fr_fr/c/[1-9][0-9]{0,6}/[a-z0-9-]{1,80}"""))
            out in setOf(TvOutlet.TF1,TvOutlet.M6)->raw.matches(Regex("""https://www\.(?:tf1|m6)\.fr/[a-z0-9-]{1,64}/direct"""))
            else->false
        }
        return if(safe) Intent(Intent.ACTION_VIEW,Uri.parse(raw)).setPackage(out.pkg) else null
    }
}
