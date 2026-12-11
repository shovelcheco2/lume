package io.github.shovelcheco2.lume.core.media.vault

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject
import javax.inject.Singleton

sealed interface VaultRequest {
    val ids: List<Long>
    val onDone: (Boolean) -> Unit

    class Hide(override val ids: List<Long>, override val onDone: (Boolean) -> Unit) : VaultRequest
    class Unhide(override val ids: List<Long>, override val onDone: (Boolean) -> Unit) : VaultRequest

    class Delete(override val ids: List<Long>, override val onDone: (Boolean) -> Unit) : VaultRequest

    class ProtectLegacy(override val onDone: (Boolean) -> Unit = {}) : VaultRequest {
        override val ids: List<Long> = emptyList()
    }
}

@Singleton
class VaultRequests @Inject constructor() {
    private val channel = Channel<VaultRequest>(Channel.BUFFERED)
    val requests: Flow<VaultRequest> = channel.receiveAsFlow()

    fun hide(ids: Collection<Long>, onDone: (Boolean) -> Unit = {}) = send(VaultRequest.Hide(ids.toList(), onDone))

    fun unhide(ids: Collection<Long>, onDone: (Boolean) -> Unit = {}) = send(VaultRequest.Unhide(ids.toList(), onDone))

    fun delete(ids: Collection<Long>, onDone: (Boolean) -> Unit = {}) = send(VaultRequest.Delete(ids.toList(), onDone))

    fun protectLegacy() = send(VaultRequest.ProtectLegacy())

    private fun send(request: VaultRequest) {
        if (request !is VaultRequest.ProtectLegacy && request.ids.isEmpty()) return
        channel.trySend(request)
    }
}
