package org.greensidegaming.chalkboard.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * For a save or delete made by a screen that closes right after. Closing cancels the scope, and
 * with system animations off that happens before the database write is done.
 */
fun CoroutineScope.launchWrite(block: suspend () -> Unit): Job =
    launch(start = CoroutineStart.UNDISPATCHED) { withContext(NonCancellable) { block() } }
