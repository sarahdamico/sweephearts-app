package com.thelaststudioonearth.sweephearts.ui.kids

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

const val KID_TO_DO_TAG = "kidToDo"
const val KID_WALLET_TAG = "kidWallet"
const val KID_MESSAGES_TAG = "kidMessages"

/** The kid's checklist of chores to do now (docs/features/kids-mode.md, To do). */
@Composable
fun KidToDoScreen() {
    KidPage("To do", "Chores your parents give you show up here when they're due.", KID_TO_DO_TAG)
}

/** The kid's wallet in this household (docs/features/kids-mode.md, Wallet). */
@Composable
fun KidWalletScreen() {
    KidPage("Wallet", "What you earn for chores shows up here.", KID_WALLET_TAG)
}

/** Decisions on what the kid sent their parents (docs/features/kids-mode.md, Messages). */
@Composable
fun KidMessagesScreen() {
    KidPage("Messages", "When a parent approves or denies a chore you did, it shows up here.", KID_MESSAGES_TAG)
}

@Composable
private fun KidPage(title: String, emptyText: String, tag: String) {
    Column(Modifier.fillMaxSize().padding(16.dp).testTag(tag), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text(emptyText, style = MaterialTheme.typography.bodyLarge)
    }
}
