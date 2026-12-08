package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.YTItem

internal object GroupedItemFilter {
    fun <Group> apply(
        groups: List<Group>,
        entries: (Group) -> List<YTItem>,
        replace: (Group, List<YTItem>) -> Group,
        transform: (List<YTItem>) -> List<YTItem>,
        preserve: (Group) -> Boolean = { false },
    ): List<Group> = groups.mapNotNull { group ->
        if (preserve(group)) {
            group
        } else {
            transform(entries(group)).takeIf { it.isNotEmpty() }?.let { filtered ->
                replace(group, filtered)
            }
        }
    }
}
