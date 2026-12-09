package dev.plume

import android.app.ActivityManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import android.os.Handler
import android.os.Looper
import android.view.FrameMetrics
import android.view.Window

internal class NovaHardware(private val a:NovaHomeActivity) {
    private var listener:Window.OnFrameMetricsAvailableListener?=null
    private val handler=Handler(Looper.getMainLooper())
    private var frames=0
    private var slow=0
    private val finish=Runnable {stop();if(a.page=="diag:hardware") a.draw()}
    private var measured=false
    fun stop(){
        handler.removeCallbacks(finish)
        listener?.let {a.window.removeOnFrameMetricsAvailableListener(it)};listener=null
    }
    fun sample(){
        stop();frames=0;slow=0;measured=true
        val budget=1e9/a.windowManager.defaultDisplay.refreshRate.takeIf {it>0f}.let {it ?: 60f}
        listener=Window.OnFrameMetricsAvailableListener {_,metrics,_->
            frames++;if(metrics.getMetric(FrameMetrics.TOTAL_DURATION)>budget) slow++
        }.also {a.window.addOnFrameMetricsAvailableListener(it,handler)}
        handler.postDelayed(finish,5000);a.draw()
    }
    fun report(add:(String,Any?)->Unit){
        fun t(fr:String,en:String)=a.words(fr,en)
        fun yes(v:Boolean)=if(v)t("Oui","Yes") else t("Non","No")
        val pm=a.packageManager;val memory=a.getSystemService(ActivityManager::class.java)
        add(t("Fabricant / modèle","Manufacturer / model"),Build.MANUFACTURER+" · "+Build.MODEL)
        add("Android / API / NOVA",Build.VERSION.RELEASE+" / "+Build.VERSION.SDK_INT+" / "+novaVersion)
        add(t("Build / correctif de sécurité","Build / security patch"),Build.DISPLAY+" · "+Build.VERSION.SECURITY_PATCH)
        add(t("Mémoire de classe / mémoire limitée","Memory class / low RAM"),memory.memoryClass.toString()+" MiB / "+yes(memory.isLowRamDevice))
        val features=listOf(PackageManager.FEATURE_LEANBACK,PackageManager.FEATURE_LIVE_TV,PackageManager.FEATURE_TELEVISION)
        add(t("Fonctions TV déclarées","Reported TV features"),features.filter(pm::hasSystemFeature).joinToString().ifEmpty {"—"})
        val display=a.windowManager.defaultDisplay
        fun mode(m:android.view.Display.Mode)="${m.physicalWidth} × ${m.physicalHeight} · ${m.refreshRate} Hz"
        add(t("Sortie physique active","Active physical output"),mode(display.mode))
        add(t("Modes de sortie disponibles","Available output modes"),display.supportedModes.map(::mode).distinct().joinToString(" / "))
        val dm=a.resources.displayMetrics
        add(t("Écran logique / densité","Logical display / density"),"${dm.widthPixels} × ${dm.heightPixels} · ${dm.densityDpi} dpi")
        val decor=a.window.decorView;val root=a.findViewById<android.view.View>(android.R.id.content)
        add(t("Fenêtre / racine mesurée","Window / measured root"),"${decor.width} × ${decor.height} / ${root.width} × ${root.height}")
        add(t("Dernier fond / image décodée","Last backdrop / decoded image"),a.lastMediaGeometry?.let {it.size+" / "+it.source} ?: "—")
        add(t("Accueil Android","Android Home"),a.remote.defaultHome ?: "—")
        add(t("NOVA par défaut / rôle disponible","NOVA default / role available"),yes(a.remote.isHome)+" / "+yes(a.remote.roleAvailable))
        add(t("Assistance Accueil / touche 123 / touches applications (filtre dans NOVA seulement)","Home assistance / 123 key / app keys (filter inside NOVA only)"),
            yes(NovaHomeRedirect.connected)+" / "+yes(NovaNumberKey.connected)+" / "+yes(NovaAppKeys.connected))
        add(t("Accès fournisseur TV","TV provider access"),yes(a.checkSelfPermission("android.permission.READ_TV_LISTINGS")==PackageManager.PERMISSION_GRANTED))
        add(t("Images / guide France / ESPN / statistiques / météo / historique / TMDB","Artwork / French guide / ESPN / statistics / weather / history / TMDB"),
            listOf(a.prefs.getBoolean("publisher_art",false),a.live.french && a.prefs.getBoolean("tv_epg_network",false),a.nba.consent,a.night.boxConsent,a.weather.consent,a.history.enabled,a.tmdb.consent).joinToString(" / ",transform=::yes))
        for((name,pkg) in listOf("Netflix" to preferredPackages[0],"Prime Video" to preferredPackages[1],"Disney+" to "com.disney.disneyplus",
            "TF1+" to TvOutlet.TF1.pkg!!,"M6+" to TvOutlet.M6.pkg!!,"Molotov" to TvOutlet.MOLOTOV.pkg!!,
            "CANAL+" to preferredPackages[2],"NBA" to NbaService.NBA.pkg,"YouTube" to NovaRemoteSetup.YOUTUBE)){
            val info=runCatching {pm.getPackageInfo(pkg,0)}.getOrNull()
            val launch=pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)
            add(name,if(info==null)t("Non détectée","Not detected") else (info.versionName ?: "—")+" · "+t("Ouverture","Launch")+" "+yes(launch?.resolveActivity(pm)?.packageName==pkg))
        }
        add(t("Processus NOVA (PSS) / cache images disque","NOVA process (PSS) / disk artwork cache"),Debug.getPss().toString()+" KiB / "+a.art.disk.occupancy+" B")
        add(t("Création → première mise en page","Creation to first layout"),a.firstLayoutMs?.let {"$it ms"} ?: "—")
        val tuner=a.live.tuner
        add(t("Tuner · entrées / chaînes / appariements","Tuner · inputs / channels / matches"),
            if(tuner.state=="idle") "—" else tuner.state+" · "+tuner.inputs+" / "+tuner.channels.size+" / "+tuner.matches.size)
        add(t("Focus → premier dessin du fond","Focus to first backdrop draw"),a.focusToDrawMs?.let {"$it ms"} ?: "—")
        val trace=a.lastBackdropKey?.let {a.art.traces.get(it+"|hero")}
        add(t("Dernière demande de fond aboutie","Last backdrop request"),trace?.let {it.elapsedMs.toString()+" ms · "+it.via} ?: "—")
        val fx=a.fx;val caps=fx.capabilities
        add(t("Effets visuels : réglage / niveau","Visual effects: setting / level"),fx.setting.key+" / "+fx.level.name.lowercase())
        add(t("Effets : plafond de l’appareil / shaders / blur système","Effects: device ceiling / shaders / system blur"),
            caps.ceiling.name.lowercase()+" / "+(if(caps.runtimeShader) t("disponibles","available") else t("absents","absent"))+" / "+(if(caps.renderEffect) t("disponible, non utilisé","available, unused") else t("absent","absent")))
        add(t("Mesure automatique : fenêtres / dernière","Automatic measure: windows / last"),fx.windows.toString()+" / "+(fx.last?.let {"%d images, %.0f %% lentes, p95 %.1f ms".format(it.frames,it.jank*100,it.p95Ms)} ?: "—"))
        add(t("Mouvements : lancés / repris / interrompus / inversés","Motion: started / retargeted / interrupted / reversed"),"${fx.motion.started} / ${fx.motion.retargeted} / ${fx.motion.interrupted} / ${fx.motion.reversed}")
        add(t("Images / au-delà du budget de trame","Frames / over frame budget"),if(!measured)"—" else "$frames / $slow"+if(listener!=null)t(" · en cours"," · measuring") else "")
    }
}
