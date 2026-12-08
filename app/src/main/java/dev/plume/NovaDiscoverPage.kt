package dev.plume

import android.app.AlertDialog
import android.text.InputFilter
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import dev.plume.discover.*

/**
 * The NOVA Discover page. Each member has a page of their own, split by provider, and the household sees what both
 * have seen without merging two histories. A title reaches a member only when the household chooses it.
 */
internal class NovaDiscoverPage(private val a:NovaHomeActivity) {
    private val u=a.ui
    private val d=a.discover
    private fun t(f:String,e:String)=a.words(f,e)
    private val rows=mutableListOf<List<View>>()
    private val headerTabs=ArrayList<View>()

    private class Entry(val key:String,val title:String,val state:String,val click:()->Unit)

    fun show() {
        u.setBackgroundColor(NovaDesign.obsidian)
        headerTabs+=novaHeader(a);rows+=headerTabs
        u.place(u,u.label("NOVA Discover",62,NovaDesign.pearl,"sans-serif-light"),76,139,1000,78)
        if(d.enabled && d.household==null && d.draft==null) d.draft=blankDraft()
        when {
            !d.enabled->intro()
            d.draft!=null->setup(d.draft!!)
            else->main()
        }
        u.linkRows(rows)
        u.focus(a.focusKey,rows.getOrNull(1)?.firstOrNull() ?: headerTabs.firstOrNull {it.isSelected} ?: headerTabs.first())
    }

    private fun blankDraft()=DiscoverDraft(arrayOf("",""),Array(2) {mutableMapOf()})
    private fun draftOf(h:Household):DiscoverDraft {
        val names=Array(2) {h.members.getOrNull(it)?.displayName ?: ""}
        val profiles=Array(2) {i->
            val member=h.members.getOrNull(i)
            mutableMapOf<ProviderId,String>().also {m->
                for(p in HouseholdSetup.providers) member?.let {mm->
                    h.bindings.firstOrNull {b->mm.id in b.members && h.accounts.firstOrNull {x->x.ref==b.account}?.provider==p}?.let {b->m[p]=b.profileLabel}
                }
            }
        }
        return DiscoverDraft(names,profiles)
    }
    private fun text(lines:List<String>,y:Int,size:Int=26,color:Int=NovaDesign.muted,height:Int=0) {
        val block=lines.joinToString("\n\n")
        u.place(u,u.label(block,size,color,lines=14).apply {gravity=Gravity.TOP},76,y,1500,if(height>0) height else 520)
    }
    private fun leave() {if(d.returnToTab) {d.returnToTab=false;a.go("discover")} else a.go("settings",restore="discover")}

    // Not switched on.
    private fun intro() {
        text(listOf(
            t("NOVA Discover est facultatif et désactivé. Il sépare, pour deux personnes du foyer, ce que Netflix et Prime Video proposent de reprendre.","NOVA Discover is optional and off. For two people in the household it keeps apart what Netflix and Prime Video offer to resume."),
            t("Tout reste sur ce téléviseur, dans un fichier qui n’entre ni dans la sauvegarde ni dans le transfert des réglages. Aucun compte, aucun mot de passe, rien n’est envoyé.","Everything stays on this TV, in a file that enters neither the backup nor the settings transfer. No account, no password, nothing is sent."),
            t("Les prénoms et les profils sont des étiquettes que vous saisissez. NOVA ne devine jamais qui regarde : un titre n’est donné à quelqu’un que lorsque vous le choisissez.","Names and profiles are labels you type. NOVA never guesses who is watching: a title goes to someone only when you choose it.")),250)
        val on=u.button(t("Activer NOVA Discover","Turn on NOVA Discover"),"discover:on",primary=true,lift=false) {d.enable(true);a.draw()}
        val back=u.button(t("Retour aux réglages","Back to settings"),"discover:leave",lift=false) {leave()}
        u.place(u,on,76,760,560,64);u.place(u,back,660,760,420,64)
        rows+=listOf(on,back)
    }

    // The household as typed.
    private fun ask(title:String,current:String,done:(String)->Unit) {
        val input=EditText(a).apply {setSingleLine();setText(current);selectAll();filters=arrayOf(InputFilter.LengthFilter(HouseholdSetup.MAX_NAME))}
        AlertDialog.Builder(a).setTitle(title).setView(input).setPositiveButton("OK") {_,_->done(input.text.toString().trim());a.draw()}
            .setNegativeButton(android.R.string.cancel,null).show()
    }
    private fun setup(dr:DiscoverDraft) {
        text(listOf(t("Saisissez les deux prénoms, puis le nom du profil que chacun utilise dans Prime Video et dans Netflix. Ce sont des étiquettes : NOVA ne les vérifie pas auprès du service. Un profil laissé vide prend le prénom.",
            "Type the two names, then the profile each person uses in Prime Video and in Netflix. They are labels: NOVA does not check them with the service. An empty profile takes the name.")),220,24,height=110)
        val columns=List(2) {i->
            val name=dr.names[i]
            val entries=mutableListOf<View>()
            u.place(u,u.label(t("Membre ","Member ")+(i+1),30,NovaDesign.accent,"sans-serif-medium"),76+i*900,350,860,50)
            val first=u.button(t("Prénom : ","Name: ")+name.ifEmpty {"—"},"discover:name:$i",lift=false) {
                ask(t("Prénom du membre ","Name of member ")+(i+1),name) {dr.names[i]=it}
            }.also {u.place(u,it,76+i*900,410,860,64)}
            entries+=first
            for((n,p) in HouseholdSetup.providers.withIndex()) {
                val declared=dr.profiles[i][p].orEmpty()
                entries+=u.button(HouseholdSetup.label(p)+t(" : profil ",": profile ")+declared.ifEmpty {name.ifEmpty {"—"}},"discover:profile:$i:${p.value}",lift=false) {
                    ask(HouseholdSetup.label(p)+" · "+t("profil de ","profile of ")+name.ifEmpty {(i+1).toString()},declared) {dr.profiles[i][p]=it}
                }.also {u.place(u,it,76+i*900,490+n*80,860,64)}
            }
            entries
        }
        val save=u.button(t("Enregistrer le foyer","Save the household"),"discover:save",primary=true,lift=false) {
            val problem=HouseholdSetup.problem(dr.names.toList())
            if(problem!=null) Toast.makeText(a,when(problem) {
                "blank"->t("Les deux prénoms sont nécessaires.","Both names are needed.");"long"->t("Un prénom est trop long.","A name is too long.")
                "same"->t("Les deux prénoms doivent différer.","The two names must differ.");else->t("Deux membres sont nécessaires.","Two members are needed.")},Toast.LENGTH_LONG).show()
            else {
                d.saveHousehold(dr.names.toList(),dr.profiles.map {it.toMap()})
                if(d.returnToTab) leave() else a.draw()
            }
        }
        val cancel=u.button(t("Annuler","Cancel"),"discover:cancel",lift=false) {d.draft=null;if(d.household==null || d.returnToTab) leave() else a.draw()}
        u.place(u,save,76,720,560,64);u.place(u,cancel,660,720,320,64)
        rows+=listOf(columns[0][0],columns[1][0]);rows+=listOf(columns[0][1],columns[1][1]);rows+=listOf(columns[0][2],columns[1][2]);rows+=listOf(save,cancel)
    }

    // The screen itself.
    private fun main() {
        val h=d.household!!
        val now=d.selected()
        val inbox=d.data.store.unattributed().filter {it.attribution!=Attribution.SHARED_HOUSEHOLD}
        val chips=h.members.map {m->m.id.value to m.displayName}+("ensemble" to t("Ensemble","Together"))+
            ("inbox" to t("À attribuer","To assign")+" ("+inbox.size+")")
        val buttons=chips.mapIndexed {i,(key,label)->u.button(label,"discover:who:$key",primary=key==now,lift=false) {d.select(key);a.draw()}.also {u.place(u,it,76+i*300,236,286,60)}}
        rows+=listOf(buttons.toList())
        val body=LinearLayout(a).apply {orientation=LinearLayout.VERTICAL;clipChildren=false}
        val columns=mutableListOf<List<View>>()
        fun caption(text:String,color:Int=NovaDesign.muted,size:Int=22,height:Int=44) {body.addView(u.label(text,size,color,lines=2),LinearLayout.LayoutParams(-1,u.px(height)))}
        val member=h.members.firstOrNull {it.id.value==now}
        when {
            member!=null -> {
                val data=d.data.store.open(member.id)
                val events=data.events().sortedByDescending {it.at}
                caption(HouseholdSetup.providers.joinToString("   ·   ") {p->HouseholdSetup.label(p)+" : "+profileOf(h,member,p)}+"   —   "+t("profils déclarés, non vérifiés","declared profiles, not verified"),NovaDesign.pearl,24)
                val perProvider=HouseholdSetup.providers.map {p->
                    p to events.filter {it.provider==p}.map {e->memberEntry(member,e,data)}
                }
                columnsView(body,perProvider.map {(p,list)->
                    Triple(HouseholdSetup.label(p)+" · "+t("profil « ","profile \"")+profileOf(h,member,p)+t(" »","\""),
                        t("Rien n’est attribué à ","Nothing is assigned to ")+member.displayName+t(" sur "," on ")+HouseholdSetup.label(p)+t(" pour l’instant."," yet."),list)
                },columns)
            }
            now=="ensemble" -> {
                val first=h.members[0];val second=h.members[1]
                val a1=d.data.store.open(first.id).events();val a2=d.data.store.open(second.id).events()
                val both=a1.map {it.content}.toSet().intersect(a2.map {it.content}.toSet()).toList()
                val shared=d.data.store.unattributed().filter {it.attribution==Attribution.SHARED_HOUSEHOLD}.sortedByDescending {it.at}
                caption(t("Deux historiques restent séparés : ici seuls les titres que les deux membres ont vus, et ce que vous avez marqué regardé ensemble.","The two histories stay apart: here only titles both members saw, and what you marked as watched together."),NovaDesign.pearl,24)
                columnsView(body,listOf(
                    Triple(t("Vus par les deux","Seen by both"),t("Aucun titre en commun pour l’instant.","No title in common yet."),
                        both.mapIndexed {i,c->Entry("discover:both:$i",d.title(c),"",{a.menu(d.title(c),t("Vu par ","Seen by ")+first.displayName+t(" et "," and ")+second.displayName+".",listOf(a.getString(R.string.n_close) to {}),carry=true)})}),
                    Triple(t("Regardés ensemble","Watched together"),t("Rien n’est marqué regardé ensemble.","Nothing is marked as watched together."),
                        shared.mapIndexed {i,e->inboxEntry(e,i,"shared")})),columns)
            }
            else -> {
                caption(t("Les reprises publiées par Netflix et Prime Video arrivent ici. Une reprise ne dit pas qui regarde : à vous de choisir.","Resumes published by Netflix and Prime Video arrive here. A resume does not say who is watching: you choose."),NovaDesign.pearl,24)
                columnsView(body,listOf(Triple(t("Titres à attribuer","Titles to assign"),t("Rien à attribuer pour l’instant. NOVA ne devine jamais qui regarde.","Nothing to assign. NOVA never guesses who is watching."),
                    inbox.sortedByDescending {it.at}.mapIndexed {i,e->inboxEntry(e,i,"inbox")})),columns,wide=true)
            }
        }
        caption("")
        caption(t("Les séries à découvrir sont dans l’onglet « Découvrir », en haut de l’écran. Les titres attribués ici les affinent.","Series to discover are in the “Discover” tab at the top of the screen. Titles assigned here refine them."),NovaDesign.muted,22,70)
        val actionRow=LinearLayout(a).apply {orientation=LinearLayout.HORIZONTAL;clipChildren=false}
        val edit=u.button(t("Modifier le foyer","Edit household"),"discover:edit",lift=false) {d.draft=draftOf(h);a.draw()}
        val erase=u.button(if(member!=null) t("Effacer les données de ","Erase the data of ")+member.displayName else t("Effacer les titres à attribuer","Erase titles to assign"),"discover:erase",lift=false) {
            a.menu(t("Effacer ?","Erase?"),if(member!=null) t("Tous les titres, notes et choix de ","All titles, ratings and choices of ")+member.displayName+t(" seront effacés de ce téléviseur."," will be erased from this TV.")
                else t("Les titres en attente seront effacés ; ils pourront revenir lors d’une prochaine lecture.","Pending titles will be erased; they may return on a later read."),
                listOf(t("Effacer","Erase") to {if(member!=null) d.eraseMember(member.id) else {d.data.store.unattributed().forEach {x->d.data.store.discard(x.id)};d.save()};a.draw()},a.getString(android.R.string.cancel) to {}),carry=true)
        }
        val all=u.button(t("Tout effacer et désactiver","Erase everything and turn off"),"discover:all",lift=false) {
            a.menu(t("Tout effacer ?","Erase everything?"),t("Le foyer, les profils déclarés et tous les titres seront supprimés de ce téléviseur, et NOVA Discover sera désactivé.","The household, declared profiles and all titles will be removed from this TV, and NOVA Discover will be turned off."),
                listOf(t("Tout effacer","Erase everything") to {d.eraseAll();d.enable(false);a.draw()},a.getString(android.R.string.cancel) to {}),carry=true)
        }
        for(b in listOf(edit,erase,all)) actionRow.addView(b,LinearLayout.LayoutParams(u.px(if(b===erase) 520 else 400),u.px(64)).apply {rightMargin=u.px(20)})
        body.addView(actionRow,LinearLayout.LayoutParams(-2,u.px(64)).apply {topMargin=u.px(8)})
        val scroll=ScrollView(a).apply {isFocusable=false;isVerticalScrollBarEnabled=false;clipChildren=false;addView(body)}
        u.place(u,scroll,76,318,1768,720)
        columns.forEach {rows+=it}
        rows+=listOf(edit,erase,all)
        // The rows built by columnsView are linked with the rows above and below.
    }

    private fun profileOf(h:Household,m:HouseholdMember,p:ProviderId):String {
        val account=h.accounts.firstOrNull {it.provider==p} ?: return m.displayName
        return h.bindings.firstOrNull {it.account==account.ref && m.id in it.members}?.profileLabel ?: m.displayName
    }
    private fun state(e:ViewingEvent,data:MemberData?):String {
        val parts=mutableListOf<String>()
        data?.ratings()?.get(e.content)?.let {parts+="★$it"}
        if(data!=null && e.content in data.watchlist()) parts+=t("À voir","To watch")
        if(data!=null && e.content in data.excluded()) parts+=t("Écarté","Set aside")
        e.progress?.let {parts+=Math.round(it*100).toString()+" %"}
        return parts.joinToString(" · ")
    }
    private fun memberEntry(m:HouseholdMember,e:ViewingEvent,data:MemberData):Entry {
        val h=d.household!!
        val other=h.members.first {it.id!=m.id}
        val name=d.title(e.content)
        return Entry("discover:item:"+e.id,name,state(e,data)) {
            val actions=mutableListOf<Pair<String,()->Unit>>()
            actions+=t("J’ai aimé (5 étoiles)","I liked it (5 stars)") to {data.rate(e.content,5);d.save();a.draw()}
            actions+=t("Moyen (3 étoiles)","So-so (3 stars)") to {data.rate(e.content,3);d.save();a.draw()}
            actions+=t("Pas aimé (1 étoile)","Did not like (1 star)") to {data.rate(e.content,1);d.save();a.draw()}
            val wanted=e.content in data.watchlist();val barred=e.content in data.excluded()
            actions+=(if(wanted) t("Retirer de À voir","Remove from To watch") else t("Mettre dans À voir","Add to To watch")) to {data.watchlist(e.content,!wanted);d.save();a.draw()}
            actions+=(if(barred) t("Autoriser de nouveau","Allow again") else t("Ne plus le proposer","Do not offer it")) to {data.exclude(e.content,!barred);d.save();a.draw()}
            actions+=t("Donner à ","Give to ")+other.displayName to {d.move(e.id,m.id,other.id);a.draw()}
            actions+=t("Remettre à attribuer","Back to assign") to {d.move(e.id,m.id,null);a.draw()}
            actions+=a.getString(R.string.n_close) to {}
            a.menu(name,HouseholdSetup.label(e.provider ?: ProviderId.NETFLIX)+" · "+t("attribué à ","assigned to ")+m.displayName+t(" par votre choix"," by your choice"),actions,carry=true)
        }
    }
    private fun inboxEntry(e:ViewingEvent,i:Int,kind:String):Entry {
        val h=d.household!!
        val name=d.title(e.content)
        val who=e.provider?.let {HouseholdSetup.label(it)+" · "} ?: ""
        return Entry("discover:$kind:$i",who+name,e.progress?.let {Math.round(it*100).toString()+" %"} ?: "") {
            val actions=mutableListOf<Pair<String,()->Unit>>()
            for(m in h.members) actions+=t("Pour ","For ")+m.displayName to {d.assign(e.id,m.id,false);a.draw()}
            if(kind=="inbox") actions+=t("Regardé ensemble","Watched together") to {d.assign(e.id,null,true);a.draw()}
            else actions+=t("Remettre à attribuer","Back to assign") to {d.assign(e.id,null,false);a.draw()}
            actions+=t("Ignorer ce titre","Ignore this title") to {d.ignore(e.id);a.draw()}
            actions+=a.getString(R.string.n_close) to {}
            a.menu(name,who+t("La reprise ne dit pas qui regarde. Choisissez à qui elle appartient.","The resume does not say who is watching. Choose who it belongs to."),actions,carry=true)
        }
    }

    /** One scrolled block of columns. Rows pair the n-th entry of each column so that the D-pad moves across them. */
    private fun columnsView(parent:LinearLayout,specs:List<Triple<String,String,List<Entry>>>,out:MutableList<List<View>>,wide:Boolean=false) {
        val width=if(wide) 1768 else 860
        val strip=LinearLayout(a).apply {orientation=LinearLayout.HORIZONTAL;clipChildren=false;gravity=Gravity.TOP}
        val views=specs.map {(title,empty,entries)->
            val col=LinearLayout(a).apply {orientation=LinearLayout.VERTICAL;clipChildren=false}
            col.addView(u.label(title,30,NovaDesign.accent,"sans-serif-medium"),LinearLayout.LayoutParams(-1,u.px(56)))
            val made=entries.map {e->
                val box=u.frame().apply {background=u.shape(NovaDesign.slate,9)}
                u.place(box,u.label(e.title,25,NovaDesign.pearl),18,0,width-300,72)
                u.place(box,u.label(e.state,23,NovaDesign.muted).apply {gravity=Gravity.CENTER_VERTICAL or Gravity.END},width-270,0,252,72)
                u.interactive(box,e.key,9,lift=false,click=e.click)
                col.addView(box,LinearLayout.LayoutParams(-1,u.px(72)).apply {bottomMargin=u.px(6)});box
            }
            if(entries.isEmpty()) col.addView(u.label(empty,23,NovaDesign.muted,lines=3),LinearLayout.LayoutParams(-1,u.px(110)))
            strip.addView(col,LinearLayout.LayoutParams(u.px(width),-2).apply {rightMargin=u.px(48)})
            made
        }
        parent.addView(strip,LinearLayout.LayoutParams(-2,-2))
        for(r in 0 until (views.maxOfOrNull {it.size} ?: 0)) out+=listOf(views.mapNotNull {it.getOrNull(r)})
    }
}
