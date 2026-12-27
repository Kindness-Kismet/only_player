package one.only.player.feature.player

object PlayerUpdatePreparation {
    private var owner: Any? = null
    private var preparation: (suspend () -> Unit)? = null

    internal fun register(owner: Any, preparation: suspend () -> Unit) {
        this.owner = owner
        this.preparation = preparation
    }

    internal fun unregister(owner: Any) {
        if (this.owner !== owner) return
        this.owner = null
        preparation = null
    }

    suspend fun prepare() {
        preparation?.invoke()
    }
}
