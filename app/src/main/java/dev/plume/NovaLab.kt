package dev.plume

import android.app.ActivityManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaDrm
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Debug
import android.view.Display
import java.util.Locale
import java.util.UUID

/** Where a figure of the Quality Lab comes from. A figure is never shown without it. */
internal enum class Provenance(val fr:String,val en:String) {
    ANDROID_API("API Android","Android API"),
    WINDOW("fenêtre mesurée","measured window"),
    MEDIA_CODEC("MediaCodecList","MediaCodecList"),
    MEDIA_DRM("MediaDrm","MediaDrm"),
    AUDIO_SINK("sortie audio","audio sink"),
    FRAME_METRICS("FrameMetrics","FrameMetrics"),
    NOVA("NOVA","NOVA"),
    DERIVED("calculé","derived"),
    ADB_ONLY("ADB seulement","ADB only"),
    UNAVAILABLE("indisponible","unavailable"),
}

internal class LabRow(val name:String,val value:String,val source:Provenance)

/** The Quality Lab's sections, in the order of its tabs. */
internal enum class LabSection(val key:String,val fr:String,val en:String) {
    SCREEN("lab-screen","Écran","Display"),
    RENDER("lab-render","Rendu","Render"),
    VIDEO("lab-video","Vidéo","Video"),
    PERF("lab-perf","Perfs","Perf"),
    NETWORK("lab-network","Réseau","Network"),
    ART("lab-art","Images","Images"),
    TESTS("lab-tests","Tests","Tests"),
    ACCEL("lab-accel","Accélération","Acceleration"),
    EXPORT("lab-export","Export","Export");
    companion object {fun of(key:String)=entries.firstOrNull {it.key==key}}
}

/** Percentiles of the frame durations of one measurement. */
internal class FrameStats(val frames:Int,val slow:Int,val p50:Float,val p90:Float,val p95:Float,val p99:Float,val worst:Float) {
    val jank:Float get()=if(frames==0) 0f else slow.toFloat()/frames
    companion object {
        fun of(durationsMs:FloatArray,count:Int,budgetMs:Float):FrameStats {
            val n=minOf(count,durationsMs.size)
            if(n==0) return FrameStats(0,0,0f,0f,0f,0f,0f)
            val sorted=durationsMs.copyOf(n).also {it.sort()}
            fun at(q:Float)=sorted[((n-1)*q).toInt()]
            return FrameStats(n,durationsMs.take(n).count {it>budgetMs},at(.5f),at(.9f),at(.95f),at(.99f),sorted[n-1])
        }
    }
    fun describe()=String.format(Locale.ROOT,"%d images · %.1f %% lentes · p50 %.1f · p90 %.1f · p95 %.1f · p99 %.1f · max %.1f ms",frames,jank*100,p50,p90,p95,p99,worst)
}

/** The report leaves the TV only as text the household copies or saves. It carries no title, address or key. */
internal object LabExport {
    private val address=Regex("""[a-zA-Z][a-zA-Z0-9+.-]*://\S+""")
    private val token=Regex("""\b[A-Za-z0-9_\-]{32,}\b""")
    private val email=Regex("""[\w.+-]+@[\w-]+\.[\w.-]+""")
    fun sanitize(text:String)=text.replace(address,"[adresse]").replace(email,"[courriel]").replace(token,"[secret]")

    fun report(version:String,rows:List<Pair<LabSection,List<LabRow>>>,french:Boolean):String {
        val out=StringBuilder("NOVA Quality Lab · NOVA ").append(version).append(" · Android ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n")
        out.append(if(french) "Aucun titre, aucune adresse, aucun identifiant ni aucune clé n’est inclus.\n" else "No title, address, identifier or key is included.\n")
        for((section,list) in rows) {
            out.append("\n## ").append(if(french) section.fr else section.en).append('\n')
            for(r in list) out.append(r.name).append(" : ").append(r.value).append("  [").append(if(french) r.source.fr else r.source.en).append("]\n")
        }
        return sanitize(out.toString())
    }
}

internal object NovaLab {
    /** What the last export did, shown on the Export tab until the page is left. */
    var note:List<LabRow> = emptyList()
    private fun yes(v:Boolean,fr:Boolean)=if(v) (if(fr) "oui" else "yes") else (if(fr) "non" else "no")

    fun rows(a:NovaHomeActivity,section:LabSection):List<LabRow> {
        val fr=a.words("fr","en")=="fr"
        fun t(f:String,e:String)=if(fr) f else e
        return when(section) {
            LabSection.SCREEN->screen(a,::t)
            LabSection.RENDER->render(a,::t)
            LabSection.VIDEO->video(a,::t)
            LabSection.PERF->perf(a,::t)
            LabSection.NETWORK->network(a,::t)
            LabSection.ART->art(a,::t)
            LabSection.TESTS->tests(a,::t)
            LabSection.ACCEL->accel(a,fr,::t)
            LabSection.EXPORT->note.ifEmpty {listOf(LabRow(t("Rapport","Report"),t("Rien d’enregistré : « Enregistrer le rapport » le copie et l’écrit dans les fichiers de NOVA","Nothing saved: \"Save the report\" copies it and writes it in NOVA's files"),Provenance.NOVA))}
        }
    }

    private fun safe(name:String,source:Provenance,t:(String,String)->String,value:()->String)=
        runCatching {LabRow(name,value(),source)}.getOrElse {LabRow(name,t("indisponible","unavailable")+" ("+it.javaClass.simpleName+")",Provenance.UNAVAILABLE)}

    private fun screen(a:NovaHomeActivity,t:(String,String)->String):List<LabRow> {
        val display=a.windowManager.defaultDisplay
        val mode=display.mode
        val decor=a.window.decorView
        val metrics=a.resources.displayMetrics
        val rows=mutableListOf<LabRow>()
        rows+=LabRow(t("Sortie physique active","Active physical output"),"${mode.physicalWidth} × ${mode.physicalHeight} · ${mode.refreshRate} Hz",Provenance.ANDROID_API)
        rows+=LabRow(t("Modes disponibles","Available modes"),display.supportedModes.map {"${it.physicalWidth}×${it.physicalHeight}@${"%.0f".format(Locale.ROOT,it.refreshRate)}"}.distinct().joinToString(" "),Provenance.ANDROID_API)
        rows+=LabRow(t("Écran logique / densité","Logical display / density"),"${metrics.widthPixels} × ${metrics.heightPixels} · ${metrics.densityDpi} dpi",Provenance.ANDROID_API)
        rows+=LabRow(t("Fenêtre de NOVA mesurée","NOVA window measured"),"${decor.width} × ${decor.height}",Provenance.WINDOW)
        rows+=LabRow(t("Composition de NOVA","NOVA composition"),"${a.ui.px(1920)} × ${a.ui.px(1080)} (${t("unités de référence 1920 × 1080","reference units 1920 × 1080")})",Provenance.NOVA)
        val ratio=if(decor.width>0) mode.physicalWidth.toFloat()/decor.width else 0f
        rows+=LabRow(t("Mise à l’échelle par le système","Scaling by the system"),
            if(decor.width<=0) "—" else if(ratio>1.05f) t("la fenêtre est plus petite que la sortie : ×","the window is smaller than the output: ×")+"%.2f".format(Locale.ROOT,ratio) else t("fenêtre et sortie de même taille","window and output the same size"),Provenance.DERIVED)
        rows+=safe(t("Types HDR annoncés par l’écran","HDR types the display reports"),Provenance.ANDROID_API,t) {
            @Suppress("DEPRECATION") val types=display.hdrCapabilities?.supportedHdrTypes?.map {
                when(it) {Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION->"Dolby Vision";Display.HdrCapabilities.HDR_TYPE_HDR10->"HDR10";Display.HdrCapabilities.HDR_TYPE_HLG->"HLG";Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS->"HDR10+";else->"type $it"}
            }.orEmpty()
            if(types.isEmpty()) t("aucun","none") else types.joinToString(", ")
        }
        rows+=LabRow(t("Gamut large","Wide gamut"),yes(display.isWideColorGamut,t("fr","en")=="fr"),Provenance.ANDROID_API)
        rows+=LabRow(t("Calque et buffers du compositeur","Compositor layer and buffers"),t("illisible par une application : adb shell dumpsys SurfaceFlinger","not readable by an application: adb shell dumpsys SurfaceFlinger"),Provenance.ADB_ONLY)
        rows+=LabRow(t("Résolution de rendu de NOVA","NOVA rendering resolution"),t("Aucune affirmation « UHD » : la fenêtre mesurée ci-dessus fait foi. Le test d’onglet Tests demande un buffer 3840 × 2160 explicite.",
            "No \"UHD\" claim: the measured window above is the evidence. The Tests tab asks for an explicit 3840 × 2160 buffer."),Provenance.NOVA)
        return rows
    }

    private fun render(a:NovaHomeActivity,t:(String,String)->String):List<LabRow> {
        val fx=a.fx;val caps=fx.capabilities
        return listOf(
            LabRow("NOVA",novaVersion,Provenance.NOVA),
            LabRow(t("Réglage / niveau actuel / plafond","Setting / current level / ceiling"),fx.setting.key+" / "+fx.level.name.lowercase()+" / "+caps.ceiling.name.lowercase(),Provenance.NOVA),
            LabRow(t("Dernière mesure automatique","Last automatic measure"),fx.last?.let {String.format(Locale.ROOT,"%d images · %.1f %% lentes · p95 %.1f ms",it.frames,it.jank*100,it.p95Ms)} ?: "—",Provenance.FRAME_METRICS),
            LabRow(t("Fenêtres mesurées depuis le démarrage","Windows measured since start"),fx.windows.toString(),Provenance.NOVA),
            LabRow(t("Mouvements lancés / repris / interrompus / inversés / immédiats","Motion started / retargeted / interrupted / reversed / immediate"),
                "${fx.motion.started} / ${fx.motion.retargeted} / ${fx.motion.interrupted} / ${fx.motion.reversed} / ${fx.motion.immediate}",Provenance.NOVA),
            LabRow(t("Accélération matérielle de la fenêtre","Window hardware acceleration"),if(a.window.decorView.isHardwareAccelerated) t("oui","yes") else t("non","no"),Provenance.ANDROID_API),
            LabRow(t("Shaders AGSL (API 33) : compilation d’essai","AGSL shaders (API 33): trial compile"),FxCapabilities.shaderProbe()+" ("+t("non utilisés par NOVA","unused by NOVA")+")",Provenance.ANDROID_API),
            LabRow(t("Flou système (RenderEffect)","System blur (RenderEffect)"),(if(caps.renderEffect) t("présent","present") else t("absent","absent"))+" ("+t("non utilisé : il floute toute la fenêtre","unused: it blurs the whole window")+")",Provenance.ANDROID_API),
            LabRow(t("Verre NOVA","NOVA glass"),t("dégradé translucide et liseré : aucun flou, aucune capture d’écran","translucent gradient and edge: no blur, no screen capture"),Provenance.NOVA),
            LabRow(t("Mémoire de classe / appareil à mémoire limitée","Memory class / low-RAM device"),"${caps.memoryClassMb} MiB / "+(if(caps.lowRam) t("oui","yes") else t("non","no")),Provenance.ANDROID_API),
            LabRow(t("Fond d’écran animé","Moving wallpaper"),if(a.prefs.getBoolean("wall_motion",true)) t("oui, gelé 0,7 s après chaque touche","yes, held 0.7 s after each key") else t("non","no"),Provenance.NOVA),
        )
    }

    private val mimes=listOf("video/avc" to "H.264","video/hevc" to "H.265 (HEVC)","video/x-vnd.on2.vp9" to "VP9","video/av01" to "AV1","video/dolby-vision" to "Dolby Vision")

    private fun video(a:NovaHomeActivity,t:(String,String)->String):List<LabRow> {
        val rows=mutableListOf<LabRow>()
        rows+=LabRow(t("Nature de ces lignes","What these lines are"),t("capacité de l’appareil : ce n’est la preuve ni d’un titre, ni d’une application, ni de la lecture","device capability: not evidence of a title, an application or of playback"),Provenance.NOVA)
        val list=runCatching {MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter {!it.isEncoder}}.getOrNull()
        for((mime,name) in mimes) rows+=safe(name,Provenance.MEDIA_CODEC,t) {
            val found=list?.filter {info->info.supportedTypes.any {it.equals(mime,true)}}.orEmpty()
            if(found.isEmpty()) t("aucun décodeur","no decoder") else found.joinToString(" · ") {info->
                val caps=info.getCapabilitiesForType(mime).videoCapabilities
                val hardware=if(Build.VERSION.SDK_INT>=29) info.isHardwareAccelerated else !info.name.startsWith("OMX.google") && !info.name.startsWith("c2.android")
                val secure=info.getCapabilitiesForType(mime).isFeatureSupported(MediaCodecInfo.CodecCapabilities.FEATURE_SecurePlayback)
                info.name+" ("+(if(hardware) t("matériel","hardware") else t("logiciel","software"))+(if(secure) ", "+t("sécurisé","secure") else "")+
                    (if(caps!=null && caps.isSizeSupported(3840,2160)) ", 2160p" else if(caps!=null && caps.isSizeSupported(1920,1080)) ", 1080p" else "")+")"
            }
        }
        rows+=safe(t("Niveau de sécurité Widevine","Widevine security level"),Provenance.MEDIA_DRM,t) {
            val drm=MediaDrm(UUID(-0x121074568629b532L,-0x5c37d8232ae2de13L))
            try {drm.getPropertyString("securityLevel")} finally {if(Build.VERSION.SDK_INT>=28) drm.close() else @Suppress("DEPRECATION") drm.release()}
        }
        if(Build.VERSION.SDK_INT>=29) {
            val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build()
            fun direct(encoding:Int)=runCatching {android.media.AudioTrack.isDirectPlaybackSupported(AudioFormat.Builder().setEncoding(encoding).setSampleRate(48_000).setChannelMask(AudioFormat.CHANNEL_OUT_5POINT1).build(),attributes)}.getOrDefault(false)
            val formats=listOf("AC-3" to AudioFormat.ENCODING_AC3,"E-AC-3" to AudioFormat.ENCODING_E_AC3,"E-AC-3 JOC (Atmos)" to AudioFormat.ENCODING_E_AC3_JOC,"DTS" to AudioFormat.ENCODING_DTS,"TrueHD" to AudioFormat.ENCODING_DOLBY_TRUEHD)
            rows+=LabRow(t("Sortie audio : lecture directe","Audio output: direct playback"),formats.joinToString(" · ") {it.first+" "+(if(direct(it.second)) "✓" else "✗")},Provenance.AUDIO_SINK)
        }
        rows+=LabRow(t("Lecteur de diagnostic","Diagnostic player"),t("onglet Tests : lit un fichier choisi par vous et affiche la taille, le codec et les images perdues relevés","Tests tab: plays a file you choose and shows the size, codec and dropped frames measured"),Provenance.NOVA)
        rows+=LabRow(t("Lecture dans les applications","Playback inside applications"),t("Netflix, Prime Video, CANAL+, Disney+ : non observable par NOVA (aucune affirmation 4K, Dolby Vision ou Atmos)","Netflix, Prime Video, CANAL+, Disney+: not observable by NOVA (no 4K, Dolby Vision or Atmos claim)"),Provenance.NOVA)
        return rows
    }

    private fun perf(a:NovaHomeActivity,t:(String,String)->String):List<LabRow> {
        val memory=Debug.MemoryInfo().also {Debug.getMemoryInfo(it)}
        val runtime=Runtime.getRuntime()
        val rows=mutableListOf<LabRow>()
        rows+=LabRow(t("Mesure locale","Local measure"),a.lab.last?.describe() ?: t("aucune : touche « Mesurer 10 s » puis utilisez la télécommande","none: press \"Measure 10 s\", then use the remote"),Provenance.FRAME_METRICS)
        rows+=LabRow(t("Mesure en cours","Measuring"),if(a.lab.measuring) t("oui","yes") else t("non","no"),Provenance.NOVA)
        rows+=LabRow("PSS / "+t("graphique","graphics")+" / "+t("natif","native")+" / Java",
            "${memory.totalPss} / ${memory.getMemoryStat("summary.graphics") ?: "—"} / ${memory.getMemoryStat("summary.native-heap") ?: "—"} / ${memory.getMemoryStat("summary.java-heap") ?: "—"} KiB",Provenance.ANDROID_API)
        rows+=LabRow(t("Tas Java utilisé / maximal","Java heap used / max"),"${(runtime.totalMemory()-runtime.freeMemory())/1024/1024} / ${runtime.maxMemory()/1024/1024} MiB",Provenance.ANDROID_API)
        rows+=LabRow(t("Images reconstructibles gardées","Rebuildable pictures held"),NovaMemory.held(a).joinToString(" · ") {t(it.fr,it.en)+" "+(it.bytes/1024)+" KiB"},Provenance.NOVA)
        rows+=LabRow(t("Démarrage : création → première mise en page","Start: creation to first layout"),a.firstLayoutMs?.let {"$it ms"} ?: "—",Provenance.NOVA)
        rows+=LabRow("gfxinfo",t("adb shell dumpsys gfxinfo dev.novatv.launcher","adb shell dumpsys gfxinfo dev.novatv.launcher"),Provenance.ADB_ONLY)
        rows+=LabRow("meminfo",t("adb shell dumpsys meminfo dev.novatv.launcher","adb shell dumpsys meminfo dev.novatv.launcher"),Provenance.ADB_ONLY)
        rows+=LabRow("Perfetto",t("adb shell perfetto … : trace de la TV, hors de NOVA","adb shell perfetto …: a trace of the TV, outside NOVA"),Provenance.ADB_ONLY)
        rows+=LabRow(t("Moniteur permanent","Permanent monitor"),t("aucun : NOVA ne mesure que pendant 10 s, à votre demande, ou pendant l’usage de la télécommande si les effets sont en mode automatique","none: NOVA measures only for 10 s on request, or while the remote is used when effects are automatic"),Provenance.NOVA)
        return rows
    }

    private fun network(a:NovaHomeActivity,t:(String,String)->String):List<LabRow> {
        val cm=a.getSystemService(ConnectivityManager::class.java)
        val caps=runCatching {cm.getNetworkCapabilities(cm.activeNetwork)}.getOrNull()
        if(caps==null) return listOf(LabRow(t("Réseau actif","Active network"),t("aucun","none"),Provenance.ANDROID_API))
        val transport=listOf(NetworkCapabilities.TRANSPORT_ETHERNET to "Ethernet",NetworkCapabilities.TRANSPORT_WIFI to "Wi-Fi",NetworkCapabilities.TRANSPORT_CELLULAR to "cellulaire",NetworkCapabilities.TRANSPORT_VPN to "VPN")
            .filter {caps.hasTransport(it.first)}.joinToString(" + ") {it.second}.ifEmpty {"?"}
        return listOf(
            LabRow(t("Transport","Transport"),transport,Provenance.ANDROID_API),
            LabRow(t("Débit descendant annoncé / montant annoncé","Advertised downlink / uplink"),"${caps.linkDownstreamBandwidthKbps / 1000} / ${caps.linkUpstreamBandwidthKbps / 1000} Mb/s",Provenance.ANDROID_API),
            LabRow(t("Internet validé par Android","Internet validated by Android"),if(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) t("oui","yes") else t("non","no"),Provenance.ANDROID_API),
            LabRow(t("Réseau facturé à l’usage","Metered"),if(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) t("non","no") else t("oui","yes"),Provenance.ANDROID_API),
            LabRow(t("Mesure de débit","Throughput test"),t("aucune : NOVA n’envoie rien sur Internet pour mesurer","none: NOVA sends nothing over the Internet to measure"),Provenance.NOVA),
        )
    }

    private fun art(a:NovaHomeActivity,t:(String,String)->String):List<LabRow> {
        val g=a.lastMediaGeometry
        return listOf(
            LabRow(t("Illustrations HTTPS autorisées","HTTPS artwork allowed"),if(a.online) t("oui","yes") else t("non","no"),Provenance.NOVA),
            LabRow(t("Cache mémoire / disque","Memory / disk cache"),"${a.art.memoryBytes} / ${a.art.disk.occupancy} B",Provenance.NOVA),
            LabRow(t("Dernière image décodée","Last decoded image"),g?.source ?: "—",Provenance.NOVA),
            LabRow(t("Image d’origine","Original artwork"),a.lastMediaOriginal ?: "—",Provenance.NOVA),
            LabRow(t("Placement de l’image (mode, échelle, translation)","Placement (mode, scale, translation)"),g?.transform ?: "—",Provenance.NOVA),
            LabRow(t("Couvre la fenêtre","Fills the window"),g?.let {if(it.covers) t("oui","yes") else t("non","no")} ?: "—",Provenance.NOVA),
            LabRow(t("Fonds TMDB sans texte trouvés","TMDB textless backdrops found"),if(a.tmdb.consent) a.tmdb.found.toString() else t("désactivé","off"),Provenance.NOVA),
            LabRow(t("Titres et adresses","Titles and addresses"),t("jamais affichés ici ni exportés","never shown here nor exported"),Provenance.NOVA),
        )
    }

    private fun tests(a:NovaHomeActivity,t:(String,String)->String):List<LabRow> = listOf(
        LabRow(t("Motifs en buffer 3840 × 2160","3840 × 2160 buffer patterns"),t("quadrillage d’un pixel, dégradé de gris, barres, mire de résolution : touches ci-dessus","one-pixel grid, grey ramp, bars, resolution chart: buttons above"),Provenance.NOVA),
        LabRow(t("Vérification du buffer","Buffer verification"),t("NOVA lit la taille du buffer obtenu ; le compositeur se vérifie par adb shell dumpsys SurfaceFlinger","NOVA reads the size of the buffer it got; the compositor is checked with adb shell dumpsys SurfaceFlinger"),Provenance.ADB_ONLY),
        LabRow(t("Dernier motif","Last pattern"),a.labSurface.last ?: "—",Provenance.NOVA),
        LabRow(t("Lecteur de diagnostic","Diagnostic player"),a.labSurface.playerLast ?: "—",Provenance.NOVA),
        LabRow(t("Mode d’affichage","Display mode"),t("les tests ne changent ni la résolution, ni la fréquence, ni la densité de la TV","the tests change neither the TV's resolution, refresh rate nor density"),Provenance.NOVA),
    )

    /** What the acceleration lab holds: the report carries the verdicts, its own export the full records. */
    private fun accel(a:NovaHomeActivity,french:Boolean,t:(String,String)->String):List<LabRow> {
        val records=a.accel.store.all()
        val rows=mutableListOf(
            LabRow(t("Laboratoire","Laboratory"),t("inactif tant qu’aucun essai n’est demandé ; processus à part, arrêté en quittant l’écran","idle until a test is asked for; separate process, stopped when the screen is left"),Provenance.NOVA),
            LabRow(t("Résultats conservés","Stored results"),records.size.toString(),Provenance.NOVA),
        )
        for(r in records.sortedBy {it.key}) rows+=LabRow(
            (if(french) r.backend.fr else r.backend.en)+" · "+workloadLabel(r.workload,french)+" ${r.size} · ${r.precision.name} · ${r.threads}",
            statusLabel(r.status,french)+(r.medianMs?.let {t(" · médiane "," · median ")+millis(it)} ?: ""),Provenance.NOVA)
        return rows
    }

    /** Every section, for the export. */
    fun all(a:NovaHomeActivity)=LabSection.entries.filter {it!=LabSection.EXPORT}.map {it to rows(a,it)}
}
