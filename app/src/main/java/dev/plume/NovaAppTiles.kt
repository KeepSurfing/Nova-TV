package dev.plume

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView

internal fun appTile(a: NovaHomeActivity, app: NovaApp, w: Int, h: Int, dock: Boolean,halo:FavoriteHalo?=null): FrameLayout {
    val u = a.ui
    val palette = when(app.pkg) {
        preferredPackages[0] -> intArrayOf(0xff612735.toInt(),0xff27151e.toInt(),0xff100e16.toInt())
        preferredPackages[1] -> intArrayOf(0xff184e68.toInt(),0xff173c56.toInt(),0xff0a1d31.toInt())
        preferredPackages[2] -> intArrayOf(0xff3c4147.toInt(),0xff20242a.toInt(),0xff101318.toInt())
        else -> intArrayOf(0xff455064.toInt(),0xff283245.toInt(),0xff171e2c.toInt())
    }
    val box = u.roundedFrame(14).apply {
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR,palette).apply {
            cornerRadius=u.px(14).toFloat(); setStroke(u.px(1),0x407e8c9c)
        }
        clipToOutline=true; contentDescription=app.label
    }
    val image = ImageView(a).apply { scaleType=ImageView.ScaleType.FIT_CENTER; importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO }
    val banner = app.kind == AppArt.BANNER
    val nativeHeight=app.icon?.intrinsicHeight ?: 0
    val padded=(h*.54f).toInt()
    val markHeight=if(!banner && nativeHeight>0) minOf(padded,(nativeHeight*2/u.unit).toInt().coerceAtLeast(1)) else padded
    val inset = if (banner) 0 else (h-markHeight)/2
    if (app.icon != null) {
        image.setImageDrawable(app.icon.constantState?.newDrawable(a.resources) ?: app.icon)
        u.place(box,image,inset,inset,w-2*inset,h-2*inset)
    } else {
        val label=u.label(app.label,if(dock) 30 else if(app.label.length>22) 31 else minOf(54,w/7),NovaDesign.pearl,"sans-serif-medium",2)
        label.gravity=Gravity.CENTER
        u.place(box,label,9,3,w-18,h-6)
    }
    a.prefs.getString("art:"+app.pkg,null)?.let { source ->
        val custom=u.art(14).apply { scaleType=ImageView.ScaleType.FIT_CENTER }
        a.art.load("picked:"+source,app.pkg,false,u.px(w)) { bitmap ->
            if(bitmap!=null && !u.released) {
                if(halo!=null) halo.tint=NovaGlow.custom("picked:"+source,bitmap)
                custom.setBackgroundColor(Color.rgb(18,23,31)); custom.setImageBitmap(bitmap)
                u.place(box,custom,0,0,w,h)
            }
        }
    }
    val key=(if(dock) "dock:" else "app:")+app.pkg
    u.interactive(box,key,14) { a.launchApp(app.pkg) }
    if(halo!=null){
        val border=box.onFocusChangeListener
        box.setOnFocusChangeListener {v,on->border.onFocusChange(v,on);halo.light(on)}
    }
    box.setOnLongClickListener {
        val pins=a.favoriteApps().map { it.pkg }
        val hidden=a.prefs.getStringSet("apps_hidden",emptySet()).orEmpty()
        val actions=mutableListOf<Pair<String,()->Unit>>()
        if(app.pkg in pins) {
            actions+=a.getString(R.string.n_unpin) to { a.setPins(pins-app.pkg) }
            val index=pins.indexOf(app.pkg)
            for (delta in listOf(-1,1)) if(index+delta in pins.indices)
                actions+=(if(delta<0) a.words("Déplacer à gauche","Move left") else a.words("Déplacer à droite","Move right")) to {
                    a.setPins(pins.toMutableList().apply { removeAt(index); add(index+delta,app.pkg) })
                }
        } else if(pins.size<7) actions+=a.getString(R.string.n_pin) to { a.setPins(pins+app.pkg) }
        actions+=(if(app.pkg in hidden) a.words("Réafficher","Unhide") else a.getString(R.string.n_hide)) to {
            a.prefs.edit().putStringSet("apps_hidden",if(app.pkg in hidden) hidden-app.pkg else hidden+app.pkg).apply(); a.draw()
        }
        if(!dock && a.libraryFilter=="all") {
            val installed=a.orderedApps()
            val index=installed.indexOfFirst { it.pkg==app.pkg }
            if(index>0) actions+=a.words("Avancer dans la bibliothèque","Move earlier in library") to { a.moveInLibrary(app.pkg,-1) }
            if(index in 0 until installed.lastIndex) actions+=a.words("Reculer dans la bibliothèque","Move later in library") to { a.moveInLibrary(app.pkg,1) }
        }
        actions+=a.words("Choisir une illustration","Choose artwork") to { a.pickDocument(app.pkg) }
        if(a.prefs.contains("art:"+app.pkg)) actions+=a.words("Illustration d’origine","Original artwork") to { a.replaceArt(app.pkg,null) }
        if(app.component!=null) actions+=a.words("Informations Android","Android app info") to {
            if(!a.launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+app.pkg)))) a.message(R.string.n_unavailable)
        }
        // What this application is on this television, from local data only: its place and what it published.
        val published=a.feed.items.count {it.pkg==app.pkg && it.observedAt==null}
        val place=when {app.pkg in pins->a.words("Application favorite de l’accueil","Favorite app on Home");app.pkg in hidden->a.words("Masquée de la bibliothèque","Hidden from the library");else->a.words("Dans la bibliothèque","In the library")}
        val offer=when {published==0->a.words("Aucune reprise publiée pour l’instant.","Nothing published to resume yet.");published==1->a.words("Une reprise publiée par cette application.","One item published for resuming.");else->a.words("$published reprises publiées par cette application.","$published items published for resuming.")}
        a.menu(app.label,place+"\n"+offer,actions,carry=true); true
    }
    return box
}
