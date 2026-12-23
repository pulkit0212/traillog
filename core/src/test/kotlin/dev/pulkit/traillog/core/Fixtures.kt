package dev.pulkit.traillog.core

fun local(
    id: String,
    resolved: Boolean = false,
    editedAt: Long = 100,
    serverVersion: Long = 0,
    revision: Long = 1,
    pending: Boolean = false,
) = Report(id, "Heron Loop", "Fallen tree", Severity.HIGH, resolved, editedAt, serverVersion, revision, pending)

fun remote(
    id: String,
    resolved: Boolean = false,
    editedAt: Long = 100,
    version: Long = 1,
) = RemoteReport(id, "Heron Loop", "Fallen tree", Severity.HIGH, resolved, editedAt, version)
