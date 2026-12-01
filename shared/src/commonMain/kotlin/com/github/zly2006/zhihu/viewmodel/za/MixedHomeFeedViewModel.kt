/*
 * Zhihu-Hyperion - Free & Ad-Free Zhihu client for all platforms.
 * Copyright (C) 2024-2026, zly2006 <i@zly2006.me>
 * Co-author: eltavine <me@eltavine.com>
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation (version 3 only).
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.github.zly2006.zhihu.viewmodel.za

import com.github.zly2006.zhihu.data.Feed
import com.github.zly2006.zhihu.data.FeedDisplayItem
import com.github.zly2006.zhihu.platform.SettingsStore
import com.github.zly2006.zhihu.viewmodel.MobileClientProvider
import com.github.zly2006.zhihu.viewmodel.ZhihuApiEnvironment
import com.github.zly2006.zhihu.viewmodel.feed.BaseFeedViewModel
import com.github.zly2006.zhihu.viewmodel.feed.HomeFeedInteractionViewModel
import com.github.zly2006.zhihu.viewmodel.feed.HomeFeedViewModel
import com.github.zly2006.zhihu.viewmodel.filter.HomeFeedFilter
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll

class MixedHomeFeedViewModel(
    settings: SettingsStore,
    filter: HomeFeedFilter,
    mobileClient: MobileClientProvider,
) : BaseFeedViewModel(settings),
    HomeFeedInteractionViewModel {
    val android = AndroidHomeFeedViewModel(settings, filter, mobileClient)
    val web = HomeFeedViewModel(settings, filter)
    override val initialUrl: String
        get() = "https://api.zhihu.com/topstory/recommend"

    /** 父类不会从子 feed 的响应里更新 lastPaging，两个子 feed 都到底才算真的到底。 */
    override val isEnd: Boolean
        get() = android.isEnd && web.isEnd

    /**
     * 父类的 refresh 只清自己的分页游标，子 feed 的 lastPaging 还停在上一页，
     * 直接刷新会拉到上一次的下一页。这里先把两个子 feed 一起复位。
     */
    override fun refresh(environment: ZhihuApiEnvironment) {
        android.resetPaginationState()
        web.resetPaginationState()
        super.refresh(environment)
    }

    init {
        android.displayItems = this.displayItems
        web.displayItems = this.displayItems
        android.latestLoadedDisplayItems = this.latestLoadedDisplayItems
        web.latestLoadedDisplayItems = this.latestLoadedDisplayItems
    }

    override suspend fun fetchFeeds(environment: ZhihuApiEnvironment) {
        coroutineScope {
            buildList {
                // 已经到底的子 feed 不再请求，避免每翻一页都白拉一次。
                if (!android.isEnd) add(async { android.fetchFeeds(environment) })
                if (!web.isEnd) add(async { web.fetchFeeds(environment) })
            }.joinAll()
        }
        isLoading = false
    }

    override suspend fun recordContentInteraction(environment: ZhihuApiEnvironment, feed: Feed) {
        web.recordContentInteraction(environment, feed)
    }

    override fun onUiContentClick(environment: ZhihuApiEnvironment, feed: Feed, item: FeedDisplayItem) {
        web.onUiContentClick(environment, feed, item)
    }
}
