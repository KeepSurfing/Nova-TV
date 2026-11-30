package dev.plume

internal object NovaLiveDemo {
    private val titles=listOf("Atelier de lumière","Routes du large","Correspondances","Le journal des arts")
    fun shows(c:LiveChannel,now:Long,scenario:String?):List<TvShow> {
        if(scenario in setOf("empty","denied") || scenario=="missing" && c.number%2==0) return emptyList()
        val hour=now-now%3600000L
        return (-1..26).map { n->
            val start=hour+n*3600000L
            TvShow(c.id,titles[Math.floorMod(c.number+n,titles.size)],start,start+3600000L)
        }
    }
}
