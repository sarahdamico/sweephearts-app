package com.thelaststudioonearth.sweephearts.ui.choremaker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewer

/**
 * The chore editor for [choreId], opened over any screen, with Delete. [onClose] runs once the chore is
 * saved or deleted, when the editor is cancelled, and when the chore turns out not to exist, such as a
 * history entry whose chore was deleted. Nothing shows while the household's chores load.
 */
@Composable
fun EditChoreDialog(
    viewer: HouseholdViewer,
    householdId: String,
    choreId: String,
    onClose: () -> Unit,
    choreMaker: ChoreMakerViewModel = viewModel(),
) {
    LaunchedEffect(householdId) { choreMaker.show(householdId) }
    LaunchedEffect(choreId) { choreMaker.clearError() }
    val chores by choreMaker.choreList.collectAsStateWithLifecycle()
    val rooms by choreMaker.rooms.collectAsStateWithLifecycle()
    val members by choreMaker.members.collectAsStateWithLifecycle()
    val vacations by choreMaker.vacations.collectAsStateWithLifecycle()
    val ui by choreMaker.ui.collectAsStateWithLifecycle()

    val loaded = chores ?: return
    val chore = loaded.find { it.id == choreId }
    LaunchedEffect(chore == null) { if (chore == null) onClose() }
    if (chore == null) return

    ChoreEditorDialog(
        existing = chore,
        rooms = rooms,
        members = members,
        viewerUid = viewer.uid,
        today = choreMaker.today(),
        state = ui,
        vacations = vacations,
        onAddRoom = choreMaker::addRoom,
        onSave = { form, answers -> choreMaker.save(form, answers, chore.id, viewer.uid, onClose) },
        onDismiss = onClose,
        onDelete = { choreMaker.delete(chore.id, onClose) },
    )
}
