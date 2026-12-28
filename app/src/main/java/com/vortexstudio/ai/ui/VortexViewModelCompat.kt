package com.vortexstudio.ai.ui

import com.vortexstudio.ai.model.VortexProject
import com.vortexstudio.ai.state.VortexViewModel

fun VortexViewModel.downloadApk(project: VortexProject) {
    downloadApk(project.id)
}

fun VortexViewModel.moveModelInPriorityOrder(model: String, delta: Int) {
    val moveUp = when {
        delta < 0 -> true
        delta > 0 -> false
        else -> return
    }
    moveModelInPriorityOrder(model, moveUp)
}

fun VortexViewModel.moveModelInPriorityOrder(index: Int, moveUp: Boolean) {
    val model = uiState.value.modelPriorityOrder.getOrNull(index) ?: return
    moveModelInPriorityOrder(model, moveUp)
}

fun VortexViewModel.moveModelInPriorityOrder(index: Int, delta: Int) {
    val model = uiState.value.modelPriorityOrder.getOrNull(index) ?: return
    val moveUp = when {
        delta < 0 -> true
        delta == 0 && index > 0 -> true
        else -> false
    }
    if (delta != 0 || index > 0) {
        moveModelInPriorityOrder(model, moveUp)
    }
}

fun VortexViewModel.moveModelInPriorityOrder(moveUp: Boolean, model: String) {
    moveModelInPriorityOrder(model, moveUp)
}

fun VortexViewModel.moveModelInPriorityOrder(delta: Int, model: String) {
    val moveUp = when {
        delta < 0 -> true
        delta > 0 -> false
        else -> return
    }
    moveModelInPriorityOrder(model, moveUp)
}
