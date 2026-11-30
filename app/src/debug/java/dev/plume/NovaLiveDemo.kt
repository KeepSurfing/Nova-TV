package dev.plume

internal object NovaLiveDemo {
    private val titles=listOf("Atelier de lumière","Routes du large","Correspondances","Le journal des arts")
    fun shows(c:LiveChannel,now:Long):List<TvShow> {
        val hour=now-now%3600000L
        return (-1..26).map { n->
            val start=hour+n*3600000L
            TvShow(c.id,titles[Math.floorMod(c.number+n,titles.size)],start,start+3600000L)
        }
    }
}
