package com.prajwalch.torrentsearch.domain.model

enum class Category(val isNSFW: Boolean = false) {
    All,
    Anime,
    Apps,
    Books,
    Games,
    Movies,
    Music,
    Porn(isNSFW = true),
    Series,
    Other,
}

/**
 * Whether a provider with these categories is an adult-only site. General
 * indexers that also have an adult category don't count: NSFW mode filters
 * their adult results instead.
 */
fun Set<Category>.isAdultOnly(): Boolean = isNotEmpty() && all { it.isNSFW }