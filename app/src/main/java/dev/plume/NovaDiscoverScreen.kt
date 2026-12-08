package dev.plume

import android.app.AlertDialog
import android.graphics.Rect
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import dev.plume.discover.*

private const val posterWidth=168
private const val posterHeight=252
/** A row shows ten posters. Only those around the focus are asked for: the artwork queue is short. */
private const val postersShown=10
private const val postersAhead=4

/**
 * The “Discover” tab: series to find on Netflix and Prime Video, one page per member and one for both, a row per
 * provider. NOVA cannot open a series inside those applications: OK opens the application and says what to search.
 */
internal class NovaDiscoverScreen(private val a:NovaHomeActivity):NovaSectionPage {
    private val u=a.ui
    private val d=a.discover
    private fun t(f:String,e:String)=a.words(f,e)
    private val rows=mutableListOf<List<View>>()
    private var tabs=emptyList<View>()
    private var entry:View?=null
    private lateinit var heading:TextView
    private lateinit var meta:TextView
    private lateinit var reason:TextView
    private lateinit var synopsis:TextView

    fun show() {
        u.setBackgroundColor(NovaDesign.obsidian)
        tabs=novaHeader(a)
        d.refresh()
        val h=d.household
        val pool=if(d.enabled && h!=null) d.pool() else null
        when {
            !d.enabled->gate(t("Découvrir propose à chacun des deux membres du foyer des séries à trouver sur Netflix et sur Prime Video.",
                    "Discover offers each of the two household members series to find on Netflix and Prime Video."),
                t("Activer NOVA Discover","Turn on NOVA Discover"),"series:enable") {d.enable(true);if(d.household==null) household() else a.draw()}
            h==null->gate(t("Saisissez les deux prénoms et le nom du profil de chacun dans Netflix et Prime Video.",
                "Type the two names and the profile each person uses in Netflix and Prime Video."),
                t("Saisir les prénoms","Type the names"),"series:household") {household()}
            !d.seriesAllowed->gate(t("Les listes viennent de The Movie Database (TMDB). Avec votre accord et votre clé, NOVA demande les séries proposées par Netflix et Prime Video dans votre pays. TMDB reçoit votre adresse IP, ce pays, la langue et votre clé : aucun titre que vous avez regardé, aucun prénom, aucun compte. Le tri pour chacun se fait sur le téléviseur.",
                    "The lists come from The Movie Database (TMDB). With your agreement and your key, NOVA asks which series Netflix and Prime Video offer in your country. TMDB receives your IP address, that country, the language and your key: no title you watched, no name, no account. Sorting for each person happens on the TV."),
                t("Autoriser la recherche sur TMDB","Allow the TMDB search"),"series:allow") {d.allowSeries(true);a.draw()}
            a.prefs.getBoolean("private",false)->gate(t("Le mode privé est actif : NOVA ne demande rien à TMDB et n’affiche pas de listes.",
                "Private mode is on: NOVA asks TMDB nothing and shows no list."),t("Foyer et titres","Household and titles"),"series:manage") {household()}
            !a.tmdb.hasKey->gate(t("Il manque votre clé TMDB (themoviedb.org, Paramètres, API). NOVA la garde sur ce téléviseur et ne la réaffiche pas.",
                "Your TMDB key is missing (themoviedb.org, Settings, API). NOVA keeps it on this TV and never shows it again."),
                t("Saisir la clé TMDB","Type the TMDB key"),"series:key") {key()}
            d.problem=="refused"&&pool==null->gate(t("TMDB refuse la clé enregistrée.","TMDB refuses the stored key."),
                t("Saisir une autre clé","Type another key"),"series:key") {key()}
            pool==null->gate(when {
                    d.searching->t("Recherche des séries…","Looking for series…")
                    a.demo->t("Aucune recherche en mode démonstration.","No search in demonstration mode.")
                    a.offline->t("Pas de connexion : les listes seront cherchées au retour du réseau.","No connection: the lists will be fetched when the network returns.")
                    else->t("TMDB ne répond pas.","TMDB does not answer.")
                },t("Réessayer","Try again"),"series:retry") {d.forgetProblem();a.draw()}
            d.tasteOf!=null->taste(h,d.tasteOf!!)
            else->lists(h,pool)
        }
        link()
        focus()
    }

    private fun focus() {
        u.focus(a.focusKey,entry ?: tabs.first {it.tag=="nav:discover"})
        // A poster far along its row takes the focus before the row is laid out: it is brought into view after.
        u.findFocus()?.let {v->v.post {v.requestRectangleOnScreen(Rect(0,0,v.width,v.height),true)}}
    }

    override fun enter(tabs:List<View>) {
        this.tabs=tabs
        val before=d.revision
        d.refresh()
        link()
        focus()
        if(d.revision!=before) u.post {a.discoverChanged()}
    }

    /** The member whose lists are shown: where Down from the tabs lands. */
    private var who:View?=null
    private fun link() {
        u.linkRows(listOf(tabs)+rows)
        who?.let {chip->tabs.forEach {it.nextFocusDownId=chip.id}}
    }

    private fun household() {d.returnToTab=true;a.go("settings:discover")}

    private fun key() {
        val input=EditText(a).apply {setSingleLine();inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD}
        AlertDialog.Builder(a).setTitle(t("Clé TMDB","TMDB key")).setView(input).setPositiveButton("OK") {_,_->
            if(!a.tmdb.key(input.text.toString())) Toast.makeText(a,t("Ce texte n’a pas la forme d’une clé TMDB","This text is not shaped like a TMDB key"),Toast.LENGTH_LONG).show()
            else {d.forgetProblem();a.draw()}
        }.setNegativeButton(android.R.string.cancel,null).show()
    }

    private fun gate(text:String,button:String,tag:String,click:()->Unit) {
        u.place(u,u.label(t("Découvrir","Discover"),62,NovaDesign.pearl,"sans-serif-light"),76,170,1000,78)
        u.place(u,u.label(text,30,NovaDesign.muted,lines=8).apply {gravity=Gravity.TOP},76,300,1300,380)
        val go=u.button(button,tag,primary=true,lift=false,click=click)
        u.place(u,go,76,720,620,68)
        rows+=listOf(go);entry=go
    }

    private fun taste(h:Household,id:MemberId) {
        val member=h.member(id) ?: return
        u.place(u,u.label(t("Goûts · ","Tastes · ")+member.displayName,48,NovaDesign.pearl,"sans-serif-light"),76,150,1400,66)
        u.place(u,u.label(t("OK sur un genre : j’aime, puis j’évite, puis sans avis. Un genre évité n’est plus proposé.",
            "OK on a genre: liked, then avoided, then no opinion. An avoided genre is not offered."),26,NovaDesign.muted,lines=2),76,226,1700,50)
        val buttons=DiscoverFeed.genres.mapIndexed {i,(genre,french,english)->
            val state=when(genre) {
                in member.preferences.likedGenres->"  ✓ "+t("j’aime","liked")
                in member.preferences.avoidedGenres->"  ✕ "+t("j’évite","avoided")
                else->""
            }
            u.button(t(french,english)+state,"series:genre:$genre",primary=genre in member.preferences.likedGenres,lift=false) {d.cycleGenre(id,genre);a.draw()}
                .also {u.place(u,it,76+(i%3)*596,300+(i/3)*92,576,70)}
        }
        rows+=buttons.chunked(3)
        val done=u.button(t("Terminé","Done"),"series:done",lift=false) {d.tasteOf=null;a.focusKey="series:taste";a.draw()}
        u.place(u,done,76,300+5*92+20,420,68)
        rows+=listOf(done);entry=buttons.first()
    }

    private fun lists(h:Household,pool:DiscoverPool) {
        val chosen=d.selected().let {s->if(s=="ensemble" || h.members.any {it.id.value==s}) s else h.members.first().id.value}
        val member=h.members.firstOrNull {it.id.value==chosen}
        var x=76
        val chips=(h.members.map {it.id.value to it.displayName}+("ensemble" to t("Ensemble","Together"))).map {(key,label)->
            u.button(label,"series:who:$key",primary=key==chosen,lift=false) {d.select(key);a.draw()}.also {u.place(u,it,x,132,250,60);x+=264}
        }
        val actions=mutableListOf<View>()
        var right=1844
        fun action(label:String,tag:String,width:Int,click:()->Unit) {
            right-=width
            actions.add(0,u.button(label,tag,lift=false,click=click).also {u.place(u,it,right,132,width,60)})
            right-=14
        }
        action(if(d.searching) t("Recherche…","Searching…") else t("Actualiser","Refresh"),"series:refresh",230) {d.refresh(true);a.draw()}
        action(t("Foyer et titres","Household and titles"),"series:manage",340) {household()}
        if(member!=null) action(t("Mes goûts","My tastes"),"series:taste",250) {d.tasteOf=member.id;a.focusKey=null;a.draw()}
        rows+=listOf(chips+actions)
        who=chips.firstOrNull {it.tag=="series:who:$chosen"}

        heading=u.label("",44,NovaDesign.pearl,"sans-serif-light").apply {tag="series-title"}
        meta=u.label("",24,NovaDesign.muted).apply {tag="series-meta"}
        reason=u.label("",25,NovaDesign.accent,"sans-serif-medium").apply {tag="series-reason"}
        synopsis=u.label("",23,NovaDesign.muted,lines=2).apply {tag="series-synopsis"}
        u.place(u,heading,76,206,1500,58);u.place(u,meta,76,264,1500,32)
        u.place(u,reason,76,298,1500,34);u.place(u,synopsis,76,334,1400,62)

        val now=d.clock()
        val taken=mutableSetOf<ContentId>()
        var y=404
        for(provider in listOf(ProviderId.NETFLIX,ProviderId.PRIME)) {
            val items=if(member!=null) DiscoverShelves.member(d.data,member,pool,provider,now,taken) else DiscoverShelves.together(d.data,pool,provider,now,taken)
            taken+=items.map {it.entry.title.id}
            val label=HouseholdSetup.label(provider)+(member?.let {t(" · profil « "," · profile “")+profileOf(h,it,provider)+t(" »","”")} ?: t(" · pour vous deux"," · for both of you"))
            u.place(u,u.label(label,28,NovaDesign.pearl,"sans-serif-medium"),76,y,1400,36)
            if(items.isEmpty()) u.place(u,u.label(t("Rien à proposer ici avec ces choix.","Nothing to offer here with these choices."),24,NovaDesign.muted),76,y+60,1200,40)
            else shelf(items,provider,member,y+40)
            y+=308
        }
        u.place(u,u.label(t("Séries et affiches : TMDB · disponibilité : JustWatch, ","Series and posters: TMDB · availability: JustWatch, ")+pool.region,19,NovaDesign.muted)
            .apply {gravity=Gravity.END},844,1030,1000,30)
        if(entry==null) entry=chips.first()
    }

    private fun profileOf(h:Household,m:HouseholdMember,p:ProviderId):String {
        val account=h.accounts.firstOrNull {it.provider==p} ?: return m.displayName
        return h.bindings.firstOrNull {it.account==account.ref && m.id in it.members}?.profileLabel ?: m.displayName
    }

    private fun shelf(items:List<ShelfItem>,provider:ProviderId,member:HouseholdMember?,y:Int) {
        val strip=LinearLayout(a).apply {orientation=LinearLayout.HORIZONTAL}
        val scroller=HorizontalScrollView(a).apply {isFocusable=false;isHorizontalScrollBarEnabled=false;overScrollMode=View.OVER_SCROLL_NEVER;addView(strip)}
        val pictures=mutableListOf<ImageView>()
        val asked=HashSet<Int>()
        fun load(range:IntRange) {
            for(i in range) if(i in items.indices && asked.add(i)) {
                val image=pictures[i]
                // The target is the longer side: a poster asked for by its width would be decoded too small.
                d.posters(TMDB_IMAGES+"w342"+items[i].entry.poster,u.px(posterHeight)) {bitmap->
                    if(bitmap!=null && !u.released) image.setImageBitmap(bitmap) else if(bitmap==null) asked.remove(i)
                }
            }
        }
        val cards=items.mapIndexed {i,item->
            val box=u.frame().apply {background=u.shape(NovaDesign.slate,10);clipToOutline=true}
            // The name stands in until the poster arrives, and stays where there is none.
            u.place(box,u.label(item.entry.title.display,22,NovaDesign.pearl,lines=5).apply {gravity=Gravity.CENTER},12,0,posterWidth-24,posterHeight)
            val image=ImageView(a).apply {scaleType=ImageView.ScaleType.CENTER_CROP}
            u.place(box,image,0,0,posterWidth,posterHeight);pictures+=image
            u.interactive(box,"series:card:${provider.value}:${item.entry.title.id.key}",10,lift=false) {menu(item,provider,member)}
            box.contentDescription=item.entry.title.display
            val own=box.onFocusChangeListener
            box.setOnFocusChangeListener {v,on->own?.onFocusChange(v,on);if(on) {describe(item,provider);load(i-postersShown+1..i+postersAhead)}}
            strip.addView(box,LinearLayout.LayoutParams(u.px(posterWidth),u.px(posterHeight)).apply {rightMargin=u.px(18)})
            box
        }
        u.place(u,scroller,76,y,1768,posterHeight)
        load(0 until postersShown)
        rows+=listOf(cards)
        if(entry==null) {entry=cards.first();describe(items.first(),provider)}
    }

    private fun genreName(id:String)=DiscoverFeed.genres.firstOrNull {it.first==id}?.let {t(it.second,it.third)}

    private fun why(item:ShelfItem,provider:ProviderId)=when(item.reason) {
        ShelfReason.WANTED->t("Dans votre liste « À voir »","On your “To watch” list")
        ShelfReason.GENRE->t("Dans vos goûts : ","In your taste: ")+(item.about?.let(::genreName) ?: "")
        ShelfReason.SIMILAR->t("Proche de « ","Close to “")+item.about+t(" », que vous avez aimé","”, which you liked")
        ShelfReason.WELL_RATED->t("Très bien notée","Very well rated")
        ShelfReason.POPULAR->t("Populaire sur ","Popular on ")+HouseholdSetup.label(provider)
    }

    private fun describe(item:ShelfItem,provider:ProviderId) {
        val title=item.entry.title
        heading.text=title.display
        val rating=title.ratings.firstOrNull()?.let {String.format(a.resources.configuration.locales[0],"%.1f/10 ",it.value)+t("sur TMDB","on TMDB")}
        meta.text=listOfNotNull(title.releaseYear?.toString(),title.genres.mapNotNull(::genreName).take(3).joinToString(", ").takeIf {it.isNotEmpty()},rating).joinToString("  ·  ")
        reason.text=why(item,provider)
        synopsis.text=title.synopsis.orEmpty()
    }

    private fun menu(item:ShelfItem,provider:ProviderId,member:HouseholdMember?) {
        val title=item.entry.title
        val name=HouseholdSetup.label(provider)
        val actions=mutableListOf<Pair<String,()->Unit>>()
        actions+=t("Ouvrir ","Open ")+name to {
            val pkg=if(provider==ProviderId.NETFLIX) "com.netflix.ninja" else "com.amazon.amazonvideo.livingroom"
            if(a.launchApp(pkg)) Toast.makeText(a,t("Cherchez « ","Search for “")+title.display+t(" » dans ","” in ")+name,Toast.LENGTH_LONG).show()
        }
        if(member!=null) {
            val wanted=title.id in d.data.store.open(member.id).watchlist()
            actions+=(if(wanted) t("Retirer de « À voir »","Remove from “To watch”") else t("Mettre dans « À voir »","Add to “To watch”")) to {d.want(item.entry,member.id,!wanted);a.draw()}
            actions+=t("Déjà vue : j’ai aimé","Seen: I liked it") to {d.judge(item.entry,member.id,true);a.draw()}
            actions+=t("Déjà vue : pas aimé","Seen: I did not like it") to {d.judge(item.entry,member.id,false);a.draw()}
            actions+=t("Pas intéressé","Not interested") to {d.setAside(item.entry,member.id);a.draw()}
        } else actions+=t("Écarter pour vous deux","Set aside for both") to {d.household?.members?.forEach {d.setAside(item.entry,it.id)};a.draw()}
        actions+=a.getString(R.string.n_close) to {}
        a.menu(title.display,t("NOVA ne peut pas ouvrir la fiche : cherchez le titre dans ","NOVA cannot open the title’s page: search for it in ")+name+".",actions,carry=true)
    }
}
