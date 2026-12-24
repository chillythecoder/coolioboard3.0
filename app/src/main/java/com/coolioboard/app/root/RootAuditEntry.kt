package com.coolioboard.app.root

/**
 * One logged, reversible thing Coolio Board asked the root manager to do.
 * [undoCommand] is null when there is nothing meaningful to reverse (e.g. a
 * read-only probe), in which case [RootManager.disableAndUndo] just skips it.
 */
data class RootAuditEntry(
    val command: String,
    val undoCommand: String?,
    val succeeded: Boolean,
    val output: String,
    val timestampMillis: Long
)

sealed interface RootOperationResult {
    /** Both the permission grant and the remote-submix capability probe succeeded. */
    data class Granted(val log: List<RootAuditEntry>) : RootOperationResult

    /** su exists and ran the command, but the platform refused the grant. */
    data class Refused(val reason: String, val log: List<RootAuditEntry>) : RootOperationResult

    /** No su binary could be reached at all. Coolio Board never attempts to obtain one. */
    data object NotAvailable : RootOperationResult

    data class Error(val message: String) : RootOperationResult
}
