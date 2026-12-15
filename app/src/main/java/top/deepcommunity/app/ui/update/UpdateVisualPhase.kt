package top.deepcommunity.app.ui.update

internal enum class UpdateVisualPhase {
    Idle, Checking, Current, Unofficial, Available, Downloading, Verifying, Permission, Failed
}

internal fun updateVisualPhase(state: UpdateState): UpdateVisualPhase = when (state) {
    UpdateState.Idle -> UpdateVisualPhase.Idle
    UpdateState.Checking -> UpdateVisualPhase.Checking
    UpdateState.Current -> UpdateVisualPhase.Current
    UpdateState.Unofficial -> UpdateVisualPhase.Unofficial
    is UpdateState.Available -> UpdateVisualPhase.Available
    is UpdateState.Downloading -> if (state.progress >= 100) UpdateVisualPhase.Verifying else UpdateVisualPhase.Downloading
    is UpdateState.Verified -> UpdateVisualPhase.Permission
    is UpdateState.Failed -> UpdateVisualPhase.Failed
}
