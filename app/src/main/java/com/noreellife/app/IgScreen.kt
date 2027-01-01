package com.noreellife.app

/**
 * What kind of Instagram screen we think is showing.
 *
 * These are guesses from labels, view ids, and the selected bottom tab.
 * Instagram can change its layout, so this will not be perfect.
 */
enum class IgScreen {
    HOME_FEED,
    STORIES,
    STORY_POSTING,
    PROFILE,
    DMS,
    REELS,
    /** A shared post or shared Reel opened from a DM, not a text message with a link. */
    SHARED_FROM_DM,
    OTHER
}
