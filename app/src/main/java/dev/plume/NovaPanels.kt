package dev.plume

import android.graphics.Color
import android.graphics.Rect
import android.view.Gravity
import android.view.View
import android.widget.*

/** The applications page. */
internal class NovaPanels(private val a: NovaHomeActivity):NovaSectionPage {
    private val u=a.ui
    private val prefs=a.prefs
    private fun t(id: Int)=a.getString(id)
    private val tabs=ArrayList<View>()
    private val rows=ArrayList<List<View>>()
    private lateinit var content: LinearLayout
    private lateinit var scroller: ScrollView
    fun show() {
        u.setBackgroundColor(NovaDesign.obsidian)
        u.place(u,u.art().apply { setImageResource(R.drawable.nova_wall); alpha=.32f },0,0,1920,1080)
        tabs+=novaHeader(a)
        u.place(u,u.label(t(R.string.n_apps),66,NovaDesign.pearl,"sans-serif-light"),76,158,1730,86)
        // The grid is cut below the filters and runs to the bottom edge.
        val top=353
        val headroom=u.px(20)
        val footroom=u.px(69)
        scroller=object:ScrollView(a) {
            // The framework brings a focused view flush with an edge, where the cut would take its enlargement
            // or the name under an application tile.
            override fun computeScrollDeltaToGetChildRectOnScreen(rect: Rect)=
                super.computeScrollDeltaToGetChildRectOnScreen(Rect(rect.left,rect.top-headroom,rect.right,rect.bottom+footroom))
        }.apply { isVerticalScrollBarEnabled=false; clipChildren=false; clipToPadding=false; isFocusable=false; setPadding(u.px(28),headroom,u.px(28),u.px(20)) }
        content=LinearLayout(a).apply { orientation=LinearLayout.VERTICAL; clipChildren=false; clipToPadding=false; setPadding(0,0,0,footroom) }
        scroller.addView(content)
        // A plain frame clips its child, here to the bounds of the scroller: NOVA frames do not.
        u.place(u,FrameLayout(a).apply { addView(scroller,-1,-1) },48,top,1824,1080-top)
        library()
        link()
    }
    override fun enter(tabs: List<View>) {
        this.tabs.clear();this.tabs+=tabs
        // A page entered from the menu starts at its top, as a newly built one does.
        if(a.focusKey?.startsWith("nav:")!=false) scroller.scrollTo(0,0)
        link()
    }
    private fun link() {
        u.linkRows(listOf(tabs)+rows)
        u.focus(a.focusKey,rows.firstOrNull()?.firstOrNull() ?: tabs.first { it.tag=="nav:"+a.page })
    }
    private fun line(text: String) {
        val label=u.label(text,26,NovaDesign.muted,lines=3)
        content.addView(label,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=u.px(24) })
    }
    private fun library() {
        val filters=listOf("all" to a.words("Installées","Installed"),"favorites" to t(R.string.n_favorites),
            "recent" to a.words("Récentes","Recent"),"video" to a.words("Vidéo","Video"),"games" to a.words("Jeux","Games"),
            "hidden" to a.words("Masquées","Hidden"),"search" to a.words("Rechercher","Search"))
        val filterRow=LinearLayout(a)
        val chips=filters.map { (key,label) ->
            u.button(label,"library:"+key,primary=a.libraryFilter==key,lift=false) {
                if(key=="search") {
                    val input=EditText(a).apply { setSingleLine(); setText(a.libraryQuery); selectAll() }
                    android.app.AlertDialog.Builder(a).setTitle(label).setView(input).setPositiveButton("OK") { _,_ ->
                        a.libraryQuery=input.text.toString().trim(); a.libraryFilter=key; a.draw()
                    }.setNegativeButton(android.R.string.cancel,null).show()
                } else { a.libraryFilter=key; a.draw() }
            }.also { filterRow.addView(it,LinearLayout.LayoutParams(u.px(if(key=="favorites") 282 else 192),u.px(55)).apply { rightMargin=u.px(16) }) }
        }
        // The filters stay in place above the scrolled grid.
        u.place(u,filterRow,76,286,1768,55); rows+=chips
        val hidden=prefs.getStringSet("apps_hidden",emptySet()).orEmpty()
        val visible=a.orderedApps().filter { it.pkg !in hidden }
        val list=when(a.libraryFilter) {
            "hidden"->a.apps.filter { it.pkg in hidden }
            "favorites"->a.favoriteApps()
            "recent"->prefs.getString("recent_apps","").orEmpty().split('|').mapNotNull { id -> visible.find { it.pkg==id } }
            "search"->visible.filter { it.label.contains(a.libraryQuery,true) }
            "video"->visible.filter { it.category==android.content.pm.ApplicationInfo.CATEGORY_VIDEO || it.pkg in preferredPackages || it.pkg=="com.google.android.youtube.tv" }
            "games"->visible.filter { it.category==android.content.pm.ApplicationInfo.CATEGORY_GAME }
            else->visible
        }
        if(list.isEmpty()) line(t(R.string.n_no_apps))
        val cols=when(prefs.getString("layout","cinema")) { "compact"->6; "balanced"->5; else->4 }
        val width=(1768-(cols-1)*28)/cols
        val height=width*9/16
        val labels=prefs.getString("tile_labels","focus")
        for(group in list.chunked(cols)) {
            val strip=LinearLayout(a).apply { clipToPadding=false; clipChildren=false }
            val tiles=group.map { app ->
                val wrap=u.frame()
                val card=appTile(a,app,width,height,false); u.place(wrap,card,0,0,width,height)
                val label=u.label(app.label,22,NovaDesign.muted).apply { gravity=Gravity.CENTER; visibility=if(labels=="always") View.VISIBLE else View.INVISIBLE }
                u.place(wrap,label,0,height+7,width,34)
                val original=card.onFocusChangeListener
                card.setOnFocusChangeListener { view,f -> original?.onFocusChange(view,f); label.visibility=if(f || labels=="always") View.VISIBLE else View.INVISIBLE }
                strip.addView(wrap,LinearLayout.LayoutParams(u.px(width),u.px(height+44)).apply { rightMargin=u.px(28) }); card
            }
            content.addView(strip,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=u.px(15) }); rows+=tiles
        }
    }
}
