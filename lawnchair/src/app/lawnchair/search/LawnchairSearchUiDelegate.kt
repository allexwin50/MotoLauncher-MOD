package app.lawnchair.search

import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import com.android.launcher3.allapps.ActivityAllAppsContainerView
import com.android.launcher3.allapps.search.AllAppsSearchUiDelegate
import com.android.launcher3.allapps.search.SearchAdapterProvider
import com.android.launcher3.views.ActivityContext

class LawnchairSearchUiDelegate(private val appsView: ActivityAllAppsContainerView<*>) : AllAppsSearchUiDelegate(appsView) {
    private val preferences = PreferenceManager2.getInstance(appsView.context)

    override fun createMainAdapterProvider(): SearchAdapterProvider<*> {
        return LawnchairSearchAdapterProvider(ActivityContext.lookupContext(appsView.context), appsView)
    }

    override fun isSearchBarFloating() = preferences.showAppDrawerSearchBarAtBottom.firstCached()
}
