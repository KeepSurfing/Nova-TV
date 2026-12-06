package dev.plume.discover

/**
 * The household as its members describe it. Names are labels the household types: nothing here knows a real person,
 * and a provider profile named like a member is a declaration, never proof of who is watching.
 */
internal object HouseholdSetup {
    /** The providers a household can declare profiles for in this release. */
    val providers=listOf(ProviderId.PRIME,ProviderId.NETFLIX)
    fun label(provider:ProviderId)=when(provider) {ProviderId.PRIME->"Prime Video";ProviderId.NETFLIX->"Netflix";else->provider.value}
    const val MAX_NAME=24

    /** Null when the names can be used, otherwise the reason. */
    fun problem(names:List<String>):String? {
        if(names.size!=2) return "two"
        if(names.any {it.isBlank()}) return "blank"
        if(names.any {it.trim().length>MAX_NAME}) return "long"
        if(names.map {normalizedTitle(it)}.toSet().size!=2) return "same"
        return null
    }

    /**
     * [profiles] holds, for each member, the profile name declared for each provider. A missing one falls back to the
     * member's own name, which is what a household that shares names with its profiles means.
     */
    fun build(names:List<String>,profiles:List<Map<ProviderId,String>>,previous:Household?,now:Long):Household {
        require(problem(names)==null) { "Names cannot be used" }
        val ids=names.indices.map {previous?.members?.getOrNull(it)?.id ?: MemberId("member-"+(it+1))}
        val members=names.indices.map {i->
            val before=previous?.member(ids[i])
            HouseholdMember(ids[i],names[i].trim(),before?.avatar,before?.createdAt ?: now,before?.preferences ?: MemberPreferences())
        }
        val accounts=providers.map {ProviderAccount(AccountRef("acc-"+it.value),it,label(it))}
        val bindings=names.indices.flatMap {i->providers.map {p->
            val declared=profiles.getOrNull(i)?.get(p)?.trim().orEmpty().ifEmpty {names[i].trim()}
            ProviderProfileBinding(AccountRef("acc-"+p.value),declared,null,setOf(ids[i]),BindingStatus.ACTIVE,Verification.USER_ASSERTED,now,now)
        }}
        return Household(members,accounts,bindings)
    }
}
