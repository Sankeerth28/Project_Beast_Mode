package com.example.data.db

/** A single Room projection, never stored as an independent grant. */
data class ExternalGrants(val coach: Boolean, val photo: Boolean, val summaries: Boolean, val wellness: Boolean)
